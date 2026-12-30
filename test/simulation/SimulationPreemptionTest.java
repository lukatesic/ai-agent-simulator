package simulation;

import configuration.ProgramParser;
import model.Agent;
import vfs.VirtualFileSystem;
import org.junit.Test;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class SimulationPreemptionTest{

	@Test
	public void higherPriorityAgentPreemptsSlotFromLowerPriorityAgent(){
		Agent b1 = new Agent("B1", 0, 5, ProgramParser.parseLines(Arrays.asList(
				"THINK 3", "THINK 3", "THINK 3")));
		Agent b2 = new Agent("B2", 2, 1, ProgramParser.parseLines(Arrays.asList(
				"THINK 1")));
		List<Agent> agents = new ArrayList<>(Arrays.asList(b1, b2));
		Simulation sim = new Simulation(agents, new VirtualFileSystem(), 1, 1, 0, false);
		sim.run();
		assertEquals(0, b1.getStartTime());
		assertEquals(10, b1.getEndTime());
		assertEquals(1, b1.getPreemptionCount());
		assertEquals(1, b1.getWaitingTime());
		assertEquals(0, b1.getBlockedTime());
		assertEquals(3, b2.getStartTime());
		assertEquals(4, b2.getEndTime());
		assertEquals(1, b2.getWaitingTime());
		assertEquals(0, b2.getPreemptionCount());
	}

	@Test
	public void agentIsNotPreemptedByAgentWithHigherPriorityNumber(){
		Agent b1 = new Agent("B1", 0, 1, ProgramParser.parseLines(Arrays.asList(
				"THINK 3", "THINK 3")));
		Agent b2 = new Agent("B2", 1, 9, ProgramParser.parseLines(Arrays.asList(
				"THINK 1")));
		List<Agent> agents = new ArrayList<>(Arrays.asList(b1,b2));
		Simulation sim = new Simulation(agents, new VirtualFileSystem(), 1, 1, 0, false);
		sim.run();
		assertEquals(0, b1.getPreemptionCount());
		assertEquals(0, b1.getWaitingTime());
		assertEquals(6, b2.getStartTime());
	}
}