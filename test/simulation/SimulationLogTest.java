package simulation;

import configuration.ProgramParser;
import model.Agent;
import vfs.VirtualFileSystem;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static org.junit.Assert.*;

public class SimulationLogTest{

    private Agent agent(String name, int arrival, int priority, String... lines){
        return new Agent(name, arrival, priority, ProgramParser.parseLines(Arrays.asList(lines)));
    }

    private List<Agent> preemptionScenario(){
        Agent low = agent("NIZAK", 0, 5, "THINK 2", "THINK 2", "THINK 2");
        Agent high = agent("VISOK", 1, 1, "THINK 2", "THINK 2");
        return new ArrayList<>(Arrays.asList(low, high));
    }

    @Test
    public void preemptionIsAlwaysRecordedInLog(){
        List<Agent> agents = preemptionScenario();
        String text = new Simulation(agents, new VirtualFileSystem(), 1, 1, 0, false).run().generate();
        assertTrue("preuzimanje mora biti vidljivo u dnevniku:\n" + text,
                text.contains("NIZAK preuzet sa slot_1 (prioritet 5), prednost dobija VISOK (prioritet 1)"));
        assertEquals(1, agents.get(0).getPreemptionCount());
    }

    @Test
    public void noContinuationLinesWithoutDetailedLog(){
        List<Agent> agents = preemptionScenario();
        String text = new Simulation(agents, new VirtualFileSystem(), 1, 1, 0, false).run().generate();
        assertFalse(text.contains("(nastavak)"));
    }

    @Test
    public void detailedLogReconstructsGanttChart(){
        List<Agent> agents = preemptionScenario();
        String text = new Simulation(agents, new VirtualFileSystem(), 1, 1, 0, true).run().generate();
        assertTrue(text.contains("slot_1 <- NIZAK (nastavak)"));
        checkLogMatchesGantt(text);
    }

    @Test
    public void detailedLogReconstructsGanttChartWithMultipleSlots(){
        Agent n1 = agent("N1", 0, 9, "THINK 2", "THINK 2", "THINK 2");
        Agent n2 = agent("N2", 0, 8, "THINK 2", "THINK 2", "THINK 2");
        Agent v1 = agent("V1", 1, 1, "THINK 1");
        Agent v2 = agent("V2", 1, 2, "THINK 1");
        List<Agent> agents = new ArrayList<>(Arrays.asList(n1, n2, v1, v2));
        String text = new Simulation(agents, new VirtualFileSystem(), 2, 1, 0, true).run().generate();
        assertEquals(1, n1.getPreemptionCount());
        assertEquals(1, n2.getPreemptionCount());
        checkLogMatchesGantt(text);
    }

    private void checkLogMatchesGantt(String report){
        int boundary = report.indexOf("=== Gantova karta ===");
        assertTrue(boundary > 0);
        String log = report.substring(0, boundary);
        String gantt = report.substring(boundary, report.indexOf("=== Zavrsno stanje agenata ==="));

        List<String> fromLog = new ArrayList<>();
        Matcher md = Pattern.compile("\\[(\\d+)\\] slot_(\\d+) <- (\\S+)").matcher(log);
        while(md.find())
            fromLog.add(md.group(1) + ":" + md.group(2) + ":" + md.group(3));

        List<String> fromGantt = new ArrayList<>();
        for(String line : gantt.split("\n")){
            Matcher ms = Pattern.compile("slot_(\\d+): (.*)").matcher(line.trim());
            if(!ms.matches())
                continue;
            String slot = ms.group(1);
            Matcher msg = Pattern.compile("\\[(\\d+),(\\d+)\\] (\\S+)").matcher(ms.group(2));
            while(msg.find()){
                if(!"idle".equals(msg.group(3)))
                    fromGantt.add(msg.group(1) + ":" + slot + ":" + msg.group(3));
            }
        }
        assertFalse("Gantova karta je prazna, test nema sta da provjeri", fromGantt.isEmpty());
        for(String segment : fromGantt)
            assertTrue("segment Gantove karte " + segment + " nema liniju u dnevniku:\n" + report, fromLog.contains(segment));
        for(String line : fromLog)
            assertTrue("linija dnevnika " + line + " nema segment u Gantovoj karti:\n" + report, fromGantt.contains(line));
    }
}