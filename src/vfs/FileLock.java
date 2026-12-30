package vfs;

import model.Agent;
import model.OpenMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FileLock{

	public static final class Waiter{
		public final Agent agent;
		public final OpenMode mode;

		Waiter(Agent agent, OpenMode mode){
			this.agent = agent;
			this.mode = mode;
		}
	}

	//agent -> broj otvorenih handle-ova kojima taj agent drzi ovu bravu
	private final Map<Agent, Integer> holders = new LinkedHashMap<>();
	//true ako bravu drzi tacno jedan agent i to ekskluzivno (write/append)
	private boolean exclusive = false;
	private final Deque<Waiter> queue = new ArrayDeque<>();

	public boolean holdsLock(Agent agent){
		return holders.containsKey(agent);
	}

	public List<Agent> currentHolders(OpenMode requestedMode){
		List<Agent> result = new ArrayList<>();
		if(requestedMode.isExclusive() || exclusive){
			result.addAll(holders.keySet());
		}
		return result;
	}

	public List<Agent> wouldWaitFor(OpenMode requestedMode){
		return dependencies(requestedMode, queue.size());
	}

	public Map<Agent, List<Agent>> waiterDependencies(){
		Map<Agent, List<Agent>> result = new LinkedHashMap<>();
		int index = 0;
		for(Waiter c : queue){
			result.put(c.agent, dependencies(c.mode, index));
			index++;
		}
		return result;
	}

	private List<Agent> dependencies(OpenMode mode, int predecessorCount){
		Set<Agent> dependencies = new LinkedHashSet<>(currentHolders(mode));
		int index = 0;
		for(Waiter c : queue){
			if(index++ >= predecessorCount){
				break;
			}
			dependencies.add(c.agent);
		}
		return new ArrayList<>(dependencies);
	}

	public boolean canGrantImmediately(Agent agent, OpenMode requestedMode){
		if(holders.containsKey(agent)){
			//agent koji vec drzi bravu ne smije cekati sam sebe;
			//nadogradnja na ekskluzivan rezim je moguca samo ako je jedini nosilac
			if(!requestedMode.isExclusive())
				return true;
			return holders.size() == 1;
		}
		if(!queue.isEmpty())
			return false;
		if(!requestedMode.isExclusive())
			return !exclusive;
		return holders.isEmpty();
	}

	public void grant(Agent agent, OpenMode mode){
		addHolder(agent, mode);
	}

	private void addHolder(Agent agent, OpenMode mode){
		Integer count = holders.get(agent);
		holders.put(agent, count == null ? 1 : count + 1);
		if(mode.isExclusive())
			exclusive = true;
	}

	public void enqueue(Agent agent, OpenMode mode){
		queue.addLast(new Waiter(agent, mode));
	}

	public List<Waiter> release(Agent agent){
		Integer count = holders.get(agent);
		if(count != null){
			if(count.intValue() <= 1)
				holders.remove(agent);
			else
				holders.put(agent, count - 1);
		}
		if(holders.isEmpty())
			exclusive = false;
		List<Waiter> granted = new ArrayList<>();
		while(!queue.isEmpty()){
			Waiter first = queue.peekFirst();
			if(first.mode == OpenMode.READ){
				if(exclusive)
					break;
				queue.pollFirst();
				addHolder(first.agent, first.mode);
				granted.add(first);
			}
			else{
				if(!holders.isEmpty())
					break;
				queue.pollFirst();
				addHolder(first.agent, first.mode);
				granted.add(first);
				break;
			}
		}
		return granted;
	}
}