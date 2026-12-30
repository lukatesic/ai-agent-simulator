package simulation;

import configuration.MountConfiguration;
import configuration.ProgramParser;
import model.Agent;
import model.Operation;
import vfs.VirtualFileSystem;
import org.junit.Before;
import org.junit.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class SimulationEdgeCasesTest{
    private Path tempDir;

    @Before
    public void setUp() throws IOException{
        tempDir = Files.createTempDirectory("ivicni-test");
        Files.write(tempDir.resolve("a.txt"), "pocetni".getBytes(StandardCharsets.UTF_8));
        Files.write(tempDir.resolve("b.txt"), new byte[0]);
    }

    private VirtualFileSystem mountWorkDir() throws IOException{
        VirtualFileSystem vfs = new VirtualFileSystem();
        vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
        return vfs;
    }

    private Agent agent(String name, int arrival, int priority, String... lines){
        return new Agent(name, arrival, priority, ProgramParser.parseLines(Arrays.asList(lines)));
    }

    @Test
    public void agentWithoutOperationsFinishesImmediatelyAndTakesNoSlot() throws IOException{
        Agent empty = new Agent("PRAZAN", 0, 1, Collections.<Operation>emptyList());
        Agent worker = agent("RADNIK", 0, 2, "OPEN /work/a.txt read as f", "READ f", "CLOSE f");
        List<Agent> agents = new ArrayList<>(Arrays.asList(empty, worker));
        SimulationReport report = new Simulation(agents, mountWorkDir(), 1, 1, 0, false).run();
        assertEquals(Agent.State.FINISHED, empty.getState());
        assertEquals(0, empty.getEndTime());
        assertEquals(0, empty.getWaitingTime());
        assertEquals("radnik odmah dobija jedini slot", 0, worker.getStartTime());
        assertEquals(Agent.State.FINISHED, worker.getState());
        assertTrue(report.generate().contains("PRAZAN nema nijednu operaciju"));
    }

    @Test
    public void programWithOnlyCommentsIsConsideredEmpty() throws IOException{
        Agent empty = agent("KOMENT", 0, 1, "# samo komentar", "   ", "");
        List<Agent> agents = new ArrayList<>(Collections.singletonList(empty));
        new Simulation(agents, mountWorkDir(), 1, 1, 0, false).run();
        assertEquals(Agent.State.FINISHED, empty.getState());
    }

    @Test
    public void agentWhoseLastOperationIsBlockingOpenFinishesProperly() throws IOException{
        Agent holder = agent("DRZALAC", 0, 1, "OPEN /work/a.txt write as h", "THINK 3", "CLOSE h");
        Agent waiter = agent("CEKALAC", 0, 2, "THINK 2", "OPEN /work/a.txt write as h");
        List<Agent> agents = new ArrayList<>(Arrays.asList(holder, waiter));
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, 0, false).run();
        assertEquals(Agent.State.FINISHED, waiter.getState());
        assertEquals("agent se zavrsava u trenutku kad dobije bravu", 5, waiter.getEndTime());
        assertEquals(2, waiter.getBlockedTime());
        assertTrue("brava mora biti otpustena zavrsetkom agenta", report.generate().contains("CEKALAC CLOSE h"));
    }

    @Test
    public void closingOneOfTwoHandlesDoesNotReleaseLock() throws IOException{
        VirtualFileSystem vfs = mountWorkDir();
        Agent reader = agent("C", 0, 1,
                "OPEN /work/a.txt read as f1", "OPEN /work/a.txt read as f2", "CLOSE f1", "THINK 5", "READ f2", "CLOSE f2");
        Agent writer = agent("P", 0, 2, "THINK 3", "OPEN /work/a.txt write as w", "WRITE w \"promijenjeno\"", "CLOSE w");
        List<Agent> agents = new ArrayList<>(Arrays.asList(reader, writer));
        SimulationReport report = new Simulation(agents, vfs, 2, 1, 0, false).run();
        String text = report.generate();
        assertTrue("pisac mora biti blokiran dok citalac drzi drugi handle:\n" + text,
                text.contains("P OPEN /work/a.txt write as w -> blokiran"));
        assertTrue("citalac mora vidjeti nepromijenjen sadrzaj:\n" + text,
                text.contains("C READ f2 -> \"pocetni\""));
        assertEquals("promijenjeno", vfs.getContent("/work/a.txt"));
    }

    @Test
    public void reopeningSameFileIsNotCycle() throws IOException{
        Agent a = agent("A", 0, 1, "OPEN /work/a.txt write as w", "OPEN /work/a.txt read as r", "CLOSE w", "CLOSE r");
        List<Agent> agents = new ArrayList<>(Collections.singletonList(a));
        SimulationReport report = new Simulation(agents, mountWorkDir(), 1, 1, 0, false).run();
        String text = report.generate();
        assertEquals("samo-zakljucavanje se ne smije brojati kao sprijecen zastoj", 0, report.rejectedLockCount());
        assertFalse(text.contains("ciklus A -> A"));
        assertTrue(text.contains("A OPEN /work/a.txt read as r -> zaključano"));
        assertEquals(Agent.State.FINISHED, a.getState());
    }

    @Test
    public void lockUpgradeWhileOthersReadIsErrorNotDeadlock() throws IOException{
        Agent up = agent("UP", 0, 1, "OPEN /work/a.txt read as r", "THINK 3", "OPEN /work/a.txt write as w", "CLOSE r");
        Agent reader = agent("CITALAC", 0, 2, "OPEN /work/a.txt read as r2", "THINK 8", "CLOSE r2");
        List<Agent> agents = new ArrayList<>(Arrays.asList(up, reader));
        SimulationReport report = new Simulation(agents, mountWorkDir(), 2, 1, 0, false).run();
        String text = report.generate();
        assertEquals(0, report.rejectedLockCount());
        assertTrue("ocekivana jasna poruka o nemogucoj nadogradnji:\n" + text,
                text.contains("nadogradnja brave na write nije moguća dok je drže i: CITALAC"));
        assertEquals(Agent.State.FINISHED, up.getState());
    }

    @Test
    public void unknownHandleAndWrongModeGiveDifferentErrors() throws IOException{
        Agent a = agent("A", 0, 1, "OPEN /work/a.txt read as r", "WRITE r \"x\"", "WRITE nema \"y\"", "CLOSE r");
        List<Agent> agents = new ArrayList<>(Collections.singletonList(a));
        String text = new Simulation(agents, mountWorkDir(), 1, 1, 0, false).run().generate();
        assertTrue("pogresan mod:\n" + text, text.contains("handle je otvoren u modu read, a WRITE zahtijeva write ili append"));
        assertTrue("nepoznat handle:\n" + text, text.contains("A WRITE nema \"y\" -> greška, nepoznat handle"));
    }

    @Test
    public void pathThroughFileDoesNotCrashSimulation() throws IOException{
        Agent a = agent("A", 0, 1, "OPEN /work/a.txt/dublje.txt write as x", "OPEN /work/b.txt append as o", "APPEND o \"radi\"", "CLOSE o");
        List<Agent> agents = new ArrayList<>(Collections.singletonList(a));
        VirtualFileSystem vfs = mountWorkDir();
        String text = new Simulation(agents, vfs, 1, 1, 0, false).run().generate();
        assertTrue("ocekivana greska agenta, a ne pad simulacije:\n" + text,
                text.contains("prolazi kroz 'a.txt' sto je datoteka, a ne direktorijum"));
        assertEquals("agent mora nastaviti sa ostatkom programa", Agent.State.FINISHED, a.getState());
        assertEquals("radi", vfs.getContent("/work/b.txt"));
    }

    @Test
    public void agentsFinishEvenWithoutExplicitClose() throws IOException{
        VirtualFileSystem vfs = mountWorkDir();
        Agent a = agent("A", 0, 1, "OPEN /work/b.txt append as o", "APPEND o \"bez close\"");
        List<Agent> agents = new ArrayList<>(Collections.singletonList(a));
        String text = new Simulation(agents, vfs, 1, 1, 0, false).run().generate();
        assertTrue("zavrsetak agenta mora otkljucati datoteku:\n" + text, text.contains("A CLOSE o"));
        assertEquals(Agent.State.FINISHED, a.getState());
        assertEquals("bez close", vfs.getContent("/work/b.txt"));
    }
}