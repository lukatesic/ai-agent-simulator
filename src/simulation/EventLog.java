package simulation;

import java.util.ArrayList;
import java.util.List;

public final class EventLog{
	private final List<String> lines = new ArrayList<>();
	
	public void add(int time, String message){
		lines.add("["+time+"] "+message);
	}
	
	public List<String> lines(){
		return lines;
	}
}