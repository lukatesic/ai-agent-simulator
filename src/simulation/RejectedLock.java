package simulation;

import model.Agent;

public final class RejectedLock{
	public final int time;
	public final Agent agent;
	public final String path;
	public final String cycleDescription;
	
	public RejectedLock(int time, Agent agent, String path, String cycleDescription){
		this.time = time;
		this.agent = agent;
		this.path = path;
		this.cycleDescription = cycleDescription;
	}
}