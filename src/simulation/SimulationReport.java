package simulation;

import model.Agent;
import vfs.VirtualFileSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

public final class SimulationReport{
	private final EventLog log;
	private final GanttChart gantt;
	private final List<Agent> agents;
	private final List<RejectedLock> rejectedLocks;
	private final VirtualFileSystem vfs;
	
	public SimulationReport(EventLog log, GanttChart gantt, List<Agent> agents, List<RejectedLock> rejectedLocks, VirtualFileSystem vfs){
		this.log = log;
		this.gantt = gantt;
		this.agents = agents;
		this.rejectedLocks = rejectedLocks;
		this.vfs = vfs;
	}
	
	public int rejectedLockCount(){
		return rejectedLocks.size();
	}
	
	public String generate(){
		StringBuilder sb = new StringBuilder();
		sb.append("=== Dnevnik dogadjaja ===\n");
		for(String line : log.lines())
			sb.append(line).append('\n');
		sb.append("=== Gantova karta ===\n");
		List<List<GanttChart.Segment>> slots = gantt.slots();
		for(int i=0; i<slots.size(); i++){
			sb.append("slot_").append(i+1).append(": ");
			List<GanttChart.Segment> segments = new ArrayList<>();
			for(GanttChart.Segment s : slots.get(i)){
				if(s.start != s.end)
					segments.add(s);
			}
			if(segments.isEmpty()){
				sb.append("(bez aktivnosti)");
			}
			for(int j=0; j<segments.size(); j++){
				GanttChart.Segment s = segments.get(j);
				String label = s.agent != null ? s.agent.name : "idle";
				sb.append('[').append(s.start).append(',').append(s.end).append("] ").append(label);
				if(j < segments.size() - 1)
					sb.append(" | ");
			}
			sb.append('\n');
		}
		sb.append("=== Zavrsno stanje agenata ===\n");
		sb.append(generateAgentTable());
		sb.append("=== Odbijena zakljucavanja ===\n");
		if(rejectedLocks.isEmpty()){
			sb.append("(nema odbijenih zakljucavanja)\n");
		}
		else{
			for(RejectedLock r : rejectedLocks){
				sb.append('[').append(r.time).append("] ").append(r.agent.name).append(" nije dobio zakljucavanje nad ").append(r.path).append(" zbog ciklusa ").append(r.cycleDescription).append('\n');
			}
		}
		sb.append("=== Zavrsno stanje VFS-a ===\n");
		List<String> paths = vfs.listAllFilePaths();
		if(paths.isEmpty()){
			sb.append("(VFS ne sadrzi nijednu datoteku)\n");
		}else{
			for(String path : paths){
				String content = vfs.getContent(path);
				sb.append(path).append(": \"").append(formatForDisplay(content)).append("\"\n");
			}
		}
		sb.append("=== Statistika ===\n");
		int rejectedCount = rejectedLocks.size();
		double averageWaitingTime = average(agents, Agent::getWaitingTime);
		double averageBlockedTime = average(agents, Agent::getBlockedTime);
		sb.append("Broj sprijecenih zastoja: ").append(rejectedCount).append('\n');
		sb.append(String.format("Prosjecno vrijeme cekanja: %.2f\n", averageWaitingTime));
		sb.append(String.format("Prosjecno vrijeme blokiranja: %.2f\n", averageBlockedTime));
		return sb.toString();
	}
	
	private double average(List<Agent> list, ToIntFunction<Agent> extractor){
		if(list.isEmpty())
			return 0.0;
		long sum = 0;
		for(Agent a: list){
			sum+= extractor.applyAsInt(a);
		}
		return sum / (double)list.size();
	}
	
	private String generateAgentTable(){
		String[] headers = {"Agent", "Status", "Dolazak", "Pocetak", "Kraj", "Cekanje", "Blokiran", "Preuzimanja"};
		List<String[]> rows = new ArrayList<>();
		for(Agent a: agents){
			rows.add(new String[]{
				a.name, 
				statusLabel(a), 
				String.valueOf(a.arrival), 
				String.valueOf(a.getStartTime()),
				String.valueOf(a.getEndTime()),
				String.valueOf(a.getWaitingTime()),
				String.valueOf(a.getBlockedTime()),
				String.valueOf(a.getPreemptionCount())
			});
		}
		int[] columnWidths = new int[headers.length];
		for(int c = 0; c < headers.length; c++){
			columnWidths[c] = headers[c].length();
			for(String[] row : rows)
				columnWidths[c] = Math.max(columnWidths[c], row[c].length());
		}
		StringBuilder sb = new StringBuilder();
		sb.append(formatRow(headers, columnWidths)).append('\n');
		for(String[] row : rows)
			sb.append(formatRow(row, columnWidths)).append('\n');
		return sb.toString();
	}
	
	private String formatRow(String[] columns, int[] columnWidths){
		StringBuilder sb = new StringBuilder();
		for(int i=0; i<columns.length; i++){
			sb.append(padRight(columns[i], columnWidths[i]));
			if(i < columns.length -1)
				sb.append(' ');
		}
		return sb.toString();
	}
	
	private String padRight(String s, int columnWidth){
		StringBuilder sb = new StringBuilder(s);
		while(sb.length() < columnWidth)
			sb.append(' ');
		return sb.toString();
	}
	
	private String statusLabel(Agent a){
		switch(a.getState()){
			case FINISHED : return "završen";
			case RUNNING: return "u radu";
			case READY: return "spreman";
			case BLOCKED: return "blokiran";
			case NEW : return "nov";
			default: return a.getState().toString();
		}
	}
	
	public static String formatForDisplay(String s){
		if(s == null)
			return "";
		return s.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t").replace("\r", "\\r");
	}
}