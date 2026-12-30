package simulation;

import configuration.MountConfiguration;
import configuration.ProgramParser;
import model.Agent;
import vfs.VirtualFileSystem;
import org.junit.Before;
import org.junit.Test;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class SimulationDeadlockTest{
	private Path tempDir;

	@Before
	public void setUp() throws IOException{
		tempDir = Files.createTempDirectory("ciklus3-test");
		Files.write(tempDir.resolve("x.txt"), new byte[0]);
		Files.write(tempDir.resolve("y.txt"), new byte[0]);
		Files.write(tempDir.resolve("z.txt"), new byte[0]);
	}

	private VirtualFileSystem mountWorkDir() throws IOException{
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/w", "rw"), null);
		return vfs;
	}

	private Agent agent(String name, int priority, String... lines){
		return new Agent(name, 0, priority, ProgramParser.parseLines(Arrays.asList(lines)));
	}

	private void assertAllFinished(List<Agent> agents){
		for(Agent a : agents){
			assertEquals("agent" + a.name +" nije zavrsio - zastoj nije sprijecen", Agent.State.FINISHED, a.getState());
		}
	}

	@Test
	public void detectsAndPreventsCycleOfLengthThree() throws IOException{
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/w", "rw"), null);
		Agent c1 = new Agent("C1", 0, 1, ProgramParser.parseLines(Arrays.asList(
				"OPEN /w/x.txt write as fx", "OPEN /w/y.txt write as fy", "CLOSE fx", "CLOSE fy")));
		Agent c2 = new Agent("C2", 0, 2, ProgramParser.parseLines(Arrays.asList(
				"OPEN /w/y.txt write as fy", "OPEN /w/z.txt write as fz", "CLOSE fy", "CLOSE fz")));
		Agent c3 = new Agent("C3", 0, 3, ProgramParser.parseLines(Arrays.asList(
				"OPEN /w/z.txt write as fz", "OPEN /w/x.txt write as fx", "CLOSE fz", "CLOSE fx")));
		List<Agent> agents = new ArrayList<>(Arrays.asList(c1, c2, c3));
		Simulation sim = new Simulation(agents, vfs, 3, 1, 0, false);
		SimulationReport report = sim.run();
		String text = report.generate();
		assertEquals(1, report.rejectedLockCount());
		assertTrue(text.contains("nastao bi ciklus C1 -> C2 -> C3 -> C1"));
		assertEquals(Agent.State.FINISHED, c1.getState());
		assertEquals(Agent.State.FINISHED, c2.getState());
		assertEquals(Agent.State.FINISHED, c3.getState());
		assertTrue(c1.getBlockedTime() > 0);
		assertEquals(0, c3.getBlockedTime());
	}

	@Test
	public void detectsCycleThroughWaitQueueNotOnlyThroughLockHolder() throws IOException{
		VirtualFileSystem vfs = mountWorkDir();
		Agent a = agent("A", 1, "OPEN /w/x.txt read as ax", "THINK 4", "OPEN /w/y.txt write as ay", "CLOSE ay" , "CLOSE ax");
		Agent c = agent("C", 2, "OPEN /w/y.txt write as cy", "THINK 1", "OPEN /w/x.txt read as cx", "CLOSE cx", "CLOSE cy");
		Agent b = agent("B", 3, "THINK 1" , "OPEN /w/x.txt write as bx", "CLOSE bx");
		List<Agent> agents = new ArrayList<>(Arrays.asList(a, c, b));
		SimulationReport report = new Simulation(agents, vfs, 3, 1, 0, false).run();
		String text = report.generate();
		assertEquals(1, report.rejectedLockCount());
		assertTrue("ciklus nije prijavljen:\n" + text , text.contains("nastao bi ciklus C -> B -> A -> C"));
		assertTrue("cekalac iza pisca u redu mora imati navedenog agenta na kog ceka:\n" + text, text.contains("C OPEN /w/x.txt read as cx -> blokiran, čeka B"));
		assertAllFinished(agents);
	}

	@Test
	public void refreshesDependenciesAfterLockHandoverToNextAgent() throws IOException{
		VirtualFileSystem vfs = mountWorkDir();
		Agent b = agent("B", 1, "OPEN /w/x.txt write as bx", "THINK 5", "CLOSE bx");
		Agent c = agent("C", 2, "OPEN /w/y.txt write as cy", "OPEN /w/x.txt write as cx", "CLOSE cx", "CLOSE cy");
		Agent a = agent("A", 3, "OPEN /w/x.txt write as ax", "OPEN /w/y.txt write as ay", "CLOSE ay", "CLOSE ax");
		List<Agent> agents = new ArrayList<>(Arrays.asList(b, c, a));
		SimulationReport report = new Simulation(agents, vfs, 3, 1, 0, false).run();
		String text = report.generate();
		assertEquals(1, report.rejectedLockCount());
		assertTrue("ciklus nije prijavljen:\n" + text, text.contains("nastao bi ciklus C -> A -> C"));
		assertAllFinished(agents);
	}
}