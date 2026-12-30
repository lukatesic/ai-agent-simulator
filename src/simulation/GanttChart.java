package simulation;

import model.Agent;
import java.util.List;
import java.util.ArrayList;
import java.util.Objects;

public final class GanttChart{
	public static final class Segment{
		public final int start;
		public int end;
		public final Agent agent;
		
		Segment(int start, Agent agent){
			this.start = start;
			this.agent = agent;
		}
	}
	
	private final List<List<Segment>> slots;
	
	public GanttChart(int slotCount){
		slots = new ArrayList<>();
		for(int i = 0; i < slotCount; i++){
			List<Segment> segments = new ArrayList<>();
			segments.add(new Segment(0, null));
			slots.add(segments);
		}
	}
	
	public void setAgent(int slotIndex, int time, Agent agent){
		List<Segment> segments = slots.get(slotIndex);
		Segment last = segments.get(segments.size() - 1);
		if(Objects.equals(last.agent, agent))
			return;
		last.end = time;
		segments.add(new Segment(time, agent));
	}
	
	public void closeAll(int finalTime){
		for(List<Segment> segments : slots){
			segments.get(segments.size() - 1).end = finalTime;
		}
	}
	
	public List<List<Segment>> slots(){
		return slots;
	}
}