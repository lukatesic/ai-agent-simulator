package simulation;

import model.Agent;
import model.OpenMode;
import model.Operation;
import model.OperationType;
import vfs.FileLock;
import vfs.VfsFile;
import vfs.VirtualFileSystem;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;

public final class Simulation{
	private final List<Agent> agents;
	private final VirtualFileSystem vfs;
	private final int slotCount;
	private final int operationDuration;
	private final int maxRetries;
	private final boolean detailedSchedulingLog;
	private final EventLog eventLog = new EventLog();
	private final List<RejectedLock> rejectedLocks = new ArrayList<>();
	private int finishedAgentCount = 0;

	public Simulation(List<Agent> agents, VirtualFileSystem vfs, int maxRunningAgents, int operationDuration, int maxRetries, boolean detailedSchedulingLog){
		this.agents = agents;
		this.vfs = vfs;
		int requested = maxRunningAgents <= 0 ? Integer.MAX_VALUE : maxRunningAgents;
		this.slotCount = Math.max(1, Math.min(requested, Math.max(1, agents.size())));
		this.operationDuration = Math.max(1, operationDuration);
		this.maxRetries = Math.max(0, maxRetries);
		this.detailedSchedulingLog = detailedSchedulingLog;
	}

	public SimulationReport run(){
		Agent[] agentsInSlots = new Agent[slotCount];
		GanttChart gantt = new GanttChart(slotCount);
		List<Agent> remainingArrivals = new ArrayList<>(agents);
		remainingArrivals.sort(Comparator.comparingInt((Agent a) -> a.arrival).thenComparingInt(a -> a.priority).thenComparing(a -> a.name));
		Map<Agent, Integer> completionTimes = new LinkedHashMap<>();
		List<Agent> readyQueue = new ArrayList<>();
		int totalAgents = agents.size();
		int currentTime = 0;
		while(finishedAgentCount < totalAgents){
			int nextArrival = remainingArrivals.isEmpty() ? Integer.MAX_VALUE : remainingArrivals.get(0).arrival;
			int nextCompletion = Integer.MAX_VALUE;
			for(int v : completionTimes.values())
				nextCompletion = Math.min(nextCompletion, v);
			int nextTime = Math.min(nextArrival, nextCompletion);
			if(nextTime == Integer.MAX_VALUE){
				break;
			}
			currentTime = nextTime;
			List<Agent> arrivedNow = new ArrayList<>();
			while(!remainingArrivals.isEmpty() && remainingArrivals.get(0).arrival == currentTime){
				arrivedNow.add(remainingArrivals.remove(0));
			}
			arrivedNow.sort(Comparator.comparingInt((Agent a) -> a.priority).thenComparing(a -> a.name));
			for(Agent a : arrivedNow){
				eventLog.add(currentTime, "Agent "+ a.name+" stigao, prioritet= "+ a.priority);
				if(!a.hasMoreOperations()){
					eventLog.add(currentTime, "Agent "+ a.name +" nema nijednu operaciju -> odmah završen");
					a.recordStart(currentTime);
					finishAgent(a, currentTime, readyQueue);
					continue;
				}
				a.enterReady(currentTime);
				readyQueue.add(a);
			}
			List<Agent> completedNow = new ArrayList<>();
			for(Map.Entry<Agent, Integer> e : completionTimes.entrySet()){
				if(e.getValue() == currentTime)
					completedNow.add(e.getKey());
			}
			completedNow.sort(Comparator.comparingInt((Agent a) -> a.priority).thenComparing(a -> a.name));
			List<Agent> continuationCandidates = new ArrayList<>();
			for(Agent a : completedNow){
				completionTimes.remove(a);
				int slotIndex = findSlotIndex(agentsInSlots, a);
				boolean blocked = resolveOperation(a, currentTime, readyQueue);
				if(blocked){
					agentsInSlots[slotIndex] = null;
					gantt.setAgent(slotIndex, currentTime, null);
				}
				else if(!a.hasMoreOperations()){
					finishAgent(a, currentTime, readyQueue);
					agentsInSlots[slotIndex] = null;
					gantt.setAgent(slotIndex, currentTime, null);
				}
				else{
					continuationCandidates.add(a);
				}
			}
			List<Integer> freeSlots = new ArrayList<>();
			for(int i=0; i<agentsInSlots.length; i++){
				if(agentsInSlots[i] == null)
					freeSlots.add(i);
			}
			List<Agent> candidates = new ArrayList<>();
			candidates.addAll(continuationCandidates);
			candidates.addAll(readyQueue);
			candidates.sort(Comparator.comparingInt((Agent a) -> a.priority).thenComparingInt(a -> a.arrival).thenComparing(a -> a.name));
			int availableSlots = freeSlots.size() + continuationCandidates.size();
			int toSelect = Math.min(availableSlots, candidates.size());
			Set<Agent> selected = new LinkedHashSet<>(candidates.subList(0, toSelect));
			Agent preemptionCause = null;
			for(Agent candidate : candidates){
				if(selected.contains(candidate) && !continuationCandidates.contains(candidate)){
					preemptionCause = candidate;
					break;
				}
			}
			for(Agent a : continuationCandidates){
				if(!selected.contains(a)){
					int slotIndex = findSlotIndex(agentsInSlots, a);
					a.incrementPreemptionCount();
					String preemptionMessage = a.name + " preuzet sa slot_" + (slotIndex+1) + " (prioritet " + a.priority + ")";
					if(preemptionCause != null){
						preemptionMessage += ", prednost dobija " + preemptionCause.name + " (prioritet " + preemptionCause.priority + ")";
					}
					eventLog.add(currentTime, preemptionMessage);
					a.enterReady(currentTime);
					readyQueue.add(a);
					agentsInSlots[slotIndex] = null;
					gantt.setAgent(slotIndex, currentTime, null);
					freeSlots.add(slotIndex);
				}
			}
			for (Agent a : continuationCandidates){
				if(selected.contains(a)){
					startNextOperation(a, currentTime, completionTimes);
				}
			}
			Collections.sort(freeSlots);
			List<Agent> selectedReady = new ArrayList<>();
			for(Agent a: candidates){
				if(selected.contains(a) && readyQueue.contains(a)){
					selectedReady.add(a);
				}
			}
			for(Agent a : selectedReady){
				if(freeSlots.isEmpty())
					break;
				int slotIndex = freeSlots.remove(0);
				readyQueue.remove(a);
				a.leaveReady(currentTime);
				boolean firstRun = a.getStartTime() < 0;
				a.recordStart(currentTime);
				agentsInSlots[slotIndex] = a;
				gantt.setAgent(slotIndex, currentTime, a);
				if(firstRun){
					eventLog.add(currentTime, "slot_"+ (slotIndex+1) +" <- "+ a.name);
				}
				else if(detailedSchedulingLog){
					eventLog.add(currentTime, "slot_"+ (slotIndex+1) +" <- "+ a.name + " (nastavak)");
				}
				startNextOperation(a, currentTime, completionTimes);
			}
		}
		gantt.closeAll(currentTime);
		return new SimulationReport(eventLog, gantt, agents, rejectedLocks, vfs);
	}

	private void startNextOperation(Agent agent, int currentTime, Map<Agent, Integer> completionTimes){
		if(!agent.hasMoreOperations()){
			throw new IllegalStateException("Agent '"+agent.name+"' je dobio slot iako nema vise operacija za izvrsavanje");
		}
		agent.recordRunning();
		Operation op = agent.currentOperation();
		int duration = (op.type == OperationType.THINK) ? Math.max(0, op.duration) : operationDuration;
		completionTimes.put(agent, currentTime + duration);
	}

	private int findSlotIndex(Agent[] arr, Agent a){
		for(int i=0; i< arr.length; i++){
			if(arr[i] == a)
				return i;
		}
		throw new IllegalStateException("Agent '"+a.name+"' nije pronadjen niti u jednom slotu");
	}

	private void finishAgent(Agent agent, int currentTime, List<Agent> readyQueue){
		List<String> handleNames = new ArrayList<>(agent.handles().keySet());
		for(String h : handleNames){
			closeHandle(agent, h, currentTime, readyQueue);
		}
		agent.recordEnd(currentTime);
		finishedAgentCount++;
	}

	private boolean resolveOperation(Agent agent, int currentTime, List<Agent> readyQueue){
		Operation op = agent.currentOperation();
		switch(op.type){
			case THINK:
				eventLog.add(currentTime, agent.name +" THINK "+op.duration);
				agent.advance();
				return false;
			case OPEN:
				return resolveOpen(agent, op, currentTime);
			case READ:
				return resolveRead(agent, op, currentTime);
			case WRITE:
				return resolveWrite(agent, op, currentTime);
			case APPEND:
				return resolveAppend(agent, op, currentTime);
			case CLOSE:
				return resolveClose(agent, op, currentTime, readyQueue);
			default:
				throw new AssertionError("Nepoznat tip operacije: "+ op.type);
		}
	}

	private boolean resolveOpen(Agent agent, Operation op, int currentTime){
		String prefix = agent.name + " OPEN "+ op.path + " "+ op.mode.description()+" as "+ op.fileHandle;
		if(agent.handles().containsKey(op.fileHandle)){
			eventLog.add(currentTime, prefix + " -> greška, naziv handle-a \""+ op.fileHandle + "\" je već u upotrebi");
			agent.advance();
			return false;
		}
		VfsFile file;
		try{
			file = vfs.resolveFile(op.path);
		}catch(IllegalArgumentException e){
			eventLog.add(currentTime, prefix + " -> greška, "+ e.getMessage());
			agent.advance();
			return false;
		}
		if(file == null){
			if(op.mode == OpenMode.READ){
				eventLog.add(currentTime, prefix +" -> greška, datoteka ne postoji");
				agent.advance();
				return false;
			}
			Boolean writeAllowed = vfs.allowsWriteForPath(op.path);
			if(writeAllowed == null){
				eventLog.add(currentTime, prefix + " -> greška, putanja nije montirana u VFS");
				agent.advance();
				return false;
			}
			if(!writeAllowed){
				eventLog.add(currentTime, prefix +" -> greška, datoteka ne postoji u okviru read-only (ro) mounta");
				agent.advance();
				return false;
			}
			try{
				file = vfs.createNew(op.path, true);
			}catch(IllegalArgumentException | IllegalStateException e){
				eventLog.add(currentTime, prefix + " -> greška, "+ e.getMessage());
				agent.advance();
				return false;
			}
		}
		else if(op.mode != OpenMode.READ && !file.allowsWrite()){
			eventLog.add(currentTime, prefix + " -> greška, datoteka je samo za čitanje (ro mount)");
			agent.advance();
			return false;
		}
		FileLock lock = file.lock();
		if(lock.canGrantImmediately(agent, op.mode)){
			lock.grant(agent, op.mode);
			agent.handles().put(op.fileHandle, new Agent.OpenFile(file, op.mode));
			eventLog.add(currentTime, prefix + " -> zaključano");
			agent.advance();
			return false;
		}
		if(lock.holdsLock(agent)){
			List<Agent> otherHolders = new ArrayList<>(lock.currentHolders(op.mode));
			otherHolders.remove(agent);
			eventLog.add(currentTime, prefix + " -> greška, agent već drži ovu datoteku, a nadogradnja brave na "+ op.mode.description() + " nije moguća dok je drže i: "+ joinNames(otherHolders));
			agent.advance();
			return false;
		}
		List<Agent> waitsFor = lock.wouldWaitFor(op.mode);
		List<Agent> cycle = buildWaitGraph().findCycleIfAdded(agent, waitsFor);
		if(cycle != null){
			String cycleStr = joinCycle(cycle);
			eventLog.add(currentTime, prefix + " -> odbijeno, nastao bi ciklus "+ cycleStr);
			rejectedLocks.add(new RejectedLock(currentTime, agent, op.path, cycleStr));
			if(agent.getLockAttemptCount() < maxRetries){
				agent.recordLockRetry();
				eventLog.add(currentTime, agent.name + " će ponovo pokušati da zaključa "+ op.path + " (ponovni pokušaj "+ agent.getLockAttemptCount() + " od "+ maxRetries + ")");
				return false;
			}
			if(maxRetries > 0){
				eventLog.add(currentTime, agent.name + " odustaje od zaključavanja "+ op.path + " nakon "+ maxRetries + " ponovnih pokušaja");
			}
			agent.advance();
			return false;
		}
		lock.enqueue(agent, op.mode);
		agent.enterBlocked(currentTime);
		eventLog.add(currentTime, prefix + " -> blokiran, čeka " + joinNames(waitsFor));
		return true;
	}

	private WaitGraph buildWaitGraph(){
		WaitGraph graph = new WaitGraph();
		for(VfsFile file : vfs.allFiles()){
			for(Map.Entry<Agent, List<Agent>> e : file.lock().waiterDependencies().entrySet()){
				graph.setEdges(e.getKey(), e.getValue());
			}
		}
		return graph;
	}

	private boolean resolveRead(Agent agent, Operation op, int currentTime){
		Agent.OpenFile h = agent.handles().get(op.fileHandle);
		if(h == null){
			eventLog.add(currentTime, agent.name + " READ "+ op.fileHandle + " -> greška, nepoznat handle");
			agent.advance();
			return false;
		}
		String content = h.file.read();
		eventLog.add(currentTime, agent.name + " READ "+ op.fileHandle+ " -> \""+SimulationReport.formatForDisplay(content)+"\"");
		agent.advance();
		return false;
	}

	private boolean resolveWrite(Agent agent, Operation op, int currentTime){
		String prefix = agent.name + " WRITE "+op.fileHandle+" \"" + SimulationReport.formatForDisplay(op.data)+"\"";
		Agent.OpenFile h = agent.handles().get(op.fileHandle);
		if(h == null){
			eventLog.add(currentTime, prefix + " -> greška, nepoznat handle");
			agent.advance();
			return false;
		}
		if(!h.mode.isExclusive()){
			eventLog.add(currentTime, prefix + " -> greška, handle je otvoren u modu "+ h.mode.description() + ", a WRITE zahtijeva write ili append");
			agent.advance();
			return false;
		}
		h.file.write(op.data);
		eventLog.add(currentTime, prefix);
		agent.advance();
		return false;
	}

	private boolean resolveAppend(Agent agent, Operation op, int currentTime){
		String prefix = agent.name + " APPEND "+op.fileHandle+" \"" + SimulationReport.formatForDisplay(op.data)+"\"";
		Agent.OpenFile h = agent.handles().get(op.fileHandle);
		if(h == null){
			eventLog.add(currentTime, prefix + " -> greška, nepoznat handle");
			agent.advance();
			return false;
		}
		if(!h.mode.isExclusive()){
			eventLog.add(currentTime, prefix + " -> greška, handle je otvoren u modu "+ h.mode.description() + ", a APPEND zahtijeva write ili append");
			agent.advance();
			return false;
		}
		h.file.append(op.data);
		eventLog.add(currentTime, prefix);
		agent.advance();
		return false;
	}

	private boolean resolveClose(Agent agent, Operation op, int currentTime, List<Agent> readyQueue){
		if(!agent.handles().containsKey(op.fileHandle)){
			eventLog.add(currentTime, agent.name+ " CLOSE "+ op.fileHandle + " -> greška, nepoznat handle");
			agent.advance();
			return false;
		}
		closeHandle(agent, op.fileHandle, currentTime, readyQueue);
		agent.advance();
		return false;
	}

	private void closeHandle(Agent agent, String handleName, int currentTime, List<Agent> readyQueue){
		Agent.OpenFile h = agent.handles().remove(handleName);
		if(h == null)
			return;
		List<FileLock.Waiter> granted = h.file.lock().release(agent);
		eventLog.add(currentTime, agent.name + " CLOSE "+ handleName);
		for(FileLock.Waiter w : granted){
			grantToWaiter(w, h.file, currentTime, readyQueue);
		}
	}

	private void grantToWaiter(FileLock.Waiter w, VfsFile file, int currentTime, List<Agent> readyQueue){
		Agent waitingAgent = w.agent;
		waitingAgent.leaveBlocked(currentTime);
		Operation op = waitingAgent.currentOperation();
		waitingAgent.handles().put(op.fileHandle, new Agent.OpenFile(file, w.mode));
		eventLog.add(currentTime, waitingAgent.name + " OPEN "+ op.path + " " + op.mode.description()+ " as "+ op.fileHandle +" -> zaključano");
		waitingAgent.advance();
		if(!waitingAgent.hasMoreOperations()){
			finishAgent(waitingAgent, currentTime, readyQueue);
			return;
		}
		waitingAgent.enterReady(currentTime);
		readyQueue.add(waitingAgent);
	}

	private static String joinNames(List<Agent> agents){
		StringBuilder sb = new StringBuilder();
		for(int i=0; i<agents.size(); i++){
			if(i > 0)
				sb.append(", ");
			sb.append(agents.get(i).name);
		}
		return sb.toString();
	}

	private static String joinCycle(List<Agent> cycle){
		StringBuilder sb = new StringBuilder();
		for(int i=0; i<cycle.size(); i++){
			if(i > 0)
				sb.append(" -> ");
			sb.append(cycle.get(i).name);
		}
		return sb.toString();
	}
}