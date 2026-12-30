package simulation;

import configuration.MountConfiguration;
import configuration.ProgramParser;
import model.Agent;
import vfs.VirtualFileSystem;
import org.junit.Before;
import org.junit.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class SimulationTwoAgentDeadlockTest{
	private Path tempDir;

	@Before
	public void setUp() throws IOException{
		tempDir = Files.createTempDirectory("primjer-test");
		Files.write(tempDir.resolve("a.txt"), new byte[0]);
		Files.write(tempDir.resolve("b.txt"), new byte[0]);
	}

	private Agent buildAgent(String name, int arrival, int priority, String... lines){
		return new Agent(name, arrival, priority, ProgramParser.parseLines(Arrays.asList(lines)));
	}

	@Test
	public void reproducesTwoAgentDeadlockExactly() throws IOException{
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		Agent a1 = buildAgent("A1", 0, 1,
				"OPEN /work/a.txt write as a",
				"OPEN /work/b.txt write as b",
				"APPEND b \"A1\\n\"",
				"CLOSE a");
		Agent a2 = buildAgent("A2", 0, 2,
				"OPEN /work/b.txt write as b",
				"OPEN /work/a.txt write as a",
				"APPEND b \"A2\\n\"",
				"CLOSE b");
		List<Agent> agents = new ArrayList<>(Arrays.asList(a1, a2));
		Simulation sim = new Simulation(agents, vfs, 2, 1, 0, false);
		SimulationReport report = sim.run();
		String text = report.generate();
		assertEquals(0, a1.getStartTime());
		assertEquals(6, a1.getEndTime());
		assertEquals(0, a1.getWaitingTime());
		assertEquals(2, a1.getBlockedTime());
		assertEquals(0, a1.getPreemptionCount());
		assertEquals(Agent.State.FINISHED, a1.getState());
		assertEquals(0, a2.getStartTime());
		assertEquals(4, a2.getEndTime());
		assertEquals(0, a2.getWaitingTime());
		assertEquals(0, a2.getBlockedTime());
		assertEquals(0, a2.getPreemptionCount());
		assertEquals(1, report.rejectedLockCount());
		assertTrue(text.contains("nastao bi ciklus A1 -> A2 -> A1"));
		assertEquals("", vfs.getContent("/work/a.txt"));
		assertEquals("A2\nA1\n", vfs.getContent("/work/b.txt"));
		assertTrue(text.contains("slot_1: [0,2] A1 | [2,4] idle | [4,6] A1"));
		assertTrue(text.contains("slot_2: [0,4] A2 | [4,6] idle"));
	}
}