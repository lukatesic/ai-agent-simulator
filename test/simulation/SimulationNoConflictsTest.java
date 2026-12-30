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

public class SimulationNoConflictsTest{
	private Path tempDir;

	@Before
	public void setUp() throws IOException{
		tempDir = Files.createTempDirectory("bez-konflikata-test");
		Files.write(tempDir.resolve("k1.txt"), new byte[0]);
		Files.write(tempDir.resolve("k2.txt"), new byte[0]);
	}

	@Test
	public void twoAgentsWorkIndependentlyWithoutAnyWaiting() throws IOException{
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		Agent k1 = new Agent("K1", 0, 1, ProgramParser.parseLines(Arrays.asList(
				"OPEN /work/k1.txt write as f", "APPEND f \"podaci1\"", "CLOSE f")));
		Agent k2 = new Agent("K2", 0, 2, ProgramParser.parseLines(Arrays.asList(
				"THINK 2", "OPEN /work/k2.txt write as f", "APPEND f \"podaci2\"", "CLOSE f")));
		List<Agent> agents = new ArrayList<>(Arrays.asList(k1,k2));
		Simulation sim = new Simulation(agents, vfs, 2, 1, 0, false);
		SimulationReport report = sim.run();
		for(Agent a : agents){
			assertEquals("agent "+ a.name +" ne smije čekati na slot", 0, a.getWaitingTime());
			assertEquals("agent "+ a.name +" ne smije biti blokiran", 0, a.getBlockedTime());
			assertEquals("agent "+ a.name +" ne smije biti preuzet", 0, a.getPreemptionCount());
			assertEquals("agent "+ a.name +" mora odma dobiti slot", 0, a.getStartTime());
			assertEquals(Agent.State.FINISHED, a.getState());
		}
		assertEquals(0, report.rejectedLockCount());
		assertEquals(3, k1.getEndTime());
		assertEquals(5, k2.getEndTime());
		assertEquals("podaci1", vfs.getContent("/work/k1.txt"));
		assertEquals("podaci2", vfs.getContent("/work/k2.txt"));
	}
}