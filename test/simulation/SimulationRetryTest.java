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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class SimulationRetryTest{
    private Path tempDir;

    @Before
    public void setUp() throws IOException{
        tempDir = Files.createTempDirectory("ponovni-pokusaj-test");
        Files.write(tempDir.resolve("a.txt"), new byte[0]);
        Files.write(tempDir.resolve("b.txt"), new byte[0]);
    }

    private VirtualFileSystem mountWorkDir() throws IOException{
        VirtualFileSystem vfs = new VirtualFileSystem();
        vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
        return vfs;
    }

    private Agent agent(String name, int priority, String... lines){
        return new Agent(name, 0, priority, ProgramParser.parseLines(Arrays.asList(lines)));
    }

    private List<Agent> crossedAgents(){
        Agent a1 = agent("A1", 1, "OPEN /work/a.txt write as a", "OPEN /work/b.txt write as b", "APPEND b \"A1\\n\"", "CLOSE a");
        Agent a2 = agent("A2", 2, "OPEN /work/b.txt write as b", "OPEN /work/a.txt write as a", "APPEND b \"A2\\n\"", "CLOSE b");
        return new ArrayList<>(Arrays.asList(a1, a2));
    }

    @Test
    public void withoutRetriesAgentSkipsOperation() throws IOException{
        List<Agent> agents = crossedAgents();
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, 0, false).run();
        String text = report.generate();
        assertEquals(1, report.rejectedLockCount());
        assertFalse("bez budzeta nema poruke o ponovnom pokusaju", text.contains("ponovo pokušati"));
        assertFalse(text.contains("odustaje od zaključavanja"));
        for(Agent a : agents)
            assertEquals(Agent.State.FINISHED, a.getState());
    }

    @Test
    public void withRetryBudgetAgentRetriesThenGivesUp() throws IOException{
        List<Agent> agents = crossedAgents();
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, 2, false).run();
        String text = report.generate();
        assertEquals("prvi pokusaj plus dva ponovna", 3, report.rejectedLockCount());
        assertTrue(text.contains("A2 će ponovo pokušati da zaključa /work/a.txt (ponovni pokušaj 1 od 2)"));
        assertTrue(text.contains("A2 će ponovo pokušati da zaključa /work/a.txt (ponovni pokušaj 2 od 2)"));
        assertTrue(text.contains("A2 odustaje od zaključavanja /work/a.txt nakon 2 ponovnih pokušaja"));
        for(Agent a : agents)
            assertEquals("budzet mora garantovati zavrsetak simulacije", Agent.State.FINISHED, a.getState());
    }

    @Test
    public void agentContinuesProgramAfterGivingUp() throws IOException{
        VirtualFileSystem vfs = mountWorkDir();
        List<Agent> agents = crossedAgents();
        new Simulation(agents, vfs, 2, 1, 1, false).run();
        assertEquals("A2 mora upisati u b i nakon neuspjelog zakljucavanja a", "A2\nA1\n", vfs.getContent("/work/b.txt"));
        assertEquals("", vfs.getContent("/work/a.txt"));
    }

    @Test
    public void retryBudgetResetsForEachOperation() throws IOException{
        Agent a1 = agent("A1", 1, "OPEN /work/a.txt write as a", "OPEN /work/b.txt write as b", "APPEND b \"A1\\n\"", "CLOSE a");
        Agent a2 = agent("A2", 2, "OPEN /work/b.txt write as b", "OPEN /work/a.txt write as prvi", "OPEN /work/a.txt write as drugi", "CLOSE b");
        List<Agent> agents = new ArrayList<>(Arrays.asList(a1, a2));
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, 1, false).run();
        assertEquals("svaka od dvije OPEN operacije dobija svjez budzet od jednog ponovnog pokusaja",
                4, report.rejectedLockCount());
        for(Agent a : agents)
            assertEquals(Agent.State.FINISHED, a.getState());
    }

    @Test
    public void simulationStillFinishesWithLargeRetryBudget() throws IOException{
        List<Agent> agents = crossedAgents();
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, 50, false).run();
        assertEquals(51, report.rejectedLockCount());
        for(Agent a : agents)
            assertEquals(Agent.State.FINISHED, a.getState());
    }

    @Test
    public void negativeRetryBudgetIsTreatedAsZero() throws IOException{
        List<Agent> agents = crossedAgents();
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, -5, false).run();
        assertEquals(1, report.rejectedLockCount());
    }
}