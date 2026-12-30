package model;

import vfs.VfsFile;

import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;

public final class Agent{
	//enumeracija stanja
	public enum State { NEW, READY, RUNNING, BLOCKED, FINISHED }

	public static final class OpenFile{
		public final VfsFile file;
		public final OpenMode mode;

		public OpenFile(VfsFile file, OpenMode mode){
			this.file = file;
			this.mode = mode;
		}
	}

	public final String name;
	public final int arrival;
	public final int priority;
	public final List<Operation> program;
	private int pc = 0;
	private State state = State.NEW;

	//statistika
	private int startTime = -1;
	private int endTime = -1;
	private int waitingTime = 0;
	private int blockedTime = 0;
	private int preemptionCount = 0;
	private int lockAttemptCount = 0;

	//pomocna polja za mjerenje trajanja trenutnog stanja
	private int readyEntryTime = -1;
	private int blockedEntryTime = -1;

	private final Map<String, OpenFile> handles = new LinkedHashMap<>();

	public Agent(String name, int arrival, int priority, List<Operation> program){
		this.name = name;
		this.arrival = arrival;
		this.priority = priority;
		this.program = program;
	}

	public boolean hasMoreOperations(){
		return pc < program.size();
	}

	public Operation currentOperation(){
		return program.get(pc);
	}

	public void advance(){
		pc++;
		lockAttemptCount = 0;
	}

	public int getLockAttemptCount(){
		return lockAttemptCount;
	}

	public void recordLockRetry(){
		lockAttemptCount++;
	}

	public Map<String, OpenFile> handles(){
		return handles;
	}

	public String getName() {
		return name;
	}

	public int getArrival() {
		return arrival;
	}

	public int getPriority() {
		return priority;
	}

	public List<Operation> getProgram() {
		return program;
	}

	public int getPc() {
		return pc;
	}

	public State getState() {
		return state;
	}

	public int getStartTime() {
		return startTime;
	}

	public int getEndTime() {
		return endTime;
	}

	public int getWaitingTime() {
		return waitingTime;
	}

	public int getBlockedTime() {
		return blockedTime;
	}

	public int getPreemptionCount() {
		return preemptionCount;
	}

	public void recordStart(int t){
		if(startTime < 0 )
			startTime = t;
		state = State.RUNNING;
	}

	public void recordRunning(){
		state = State.RUNNING;
	}

	public void recordEnd(int t){
		endTime = t;
		state = State.FINISHED;
	}

	public void enterReady(int t){
		readyEntryTime = t;
		state = State.READY;
	}

	public void leaveReady(int t){
		if(readyEntryTime >= 0){
			waitingTime += (t - readyEntryTime);
			readyEntryTime = -1;
		}
	}

	public void enterBlocked(int t){
		blockedEntryTime = t;
		state = State.BLOCKED;
	}

	public void leaveBlocked(int t){
		if(blockedEntryTime >= 0){
			blockedTime += (t - blockedEntryTime);
			blockedEntryTime = -1;
		}
	}

	public void incrementPreemptionCount() {
		preemptionCount++;
	}

	@Override
	public String toString(){
		return name;
	}
}