package configuration;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;

public class SimulationConfigurationTest{

    private SimulationConfiguration parse(String json){
        return SimulationConfiguration.fromJson(Json.parse(json), ".");
    }

    @Test
    public void readsAllSettingsAndDefaultValues(){
        SimulationConfiguration config = parse("{\"settings\": {\"max_running_agents\": 3, \"operation_duration\": 2,"
                + " \"max_lock_retries\": 4, \"random_seed\": 99, \"log_scheduling\": true}}");
        assertEquals(3, config.maxRunningAgents);
        assertEquals(2, config.operationDuration);
        assertEquals(4, config.maxRetries);
        assertEquals(99L, config.baseSeed);
        assertTrue(config.detailedSchedulingLog);
    }

    @Test
    public void usesDefaultValuesWithoutSettings(){
        SimulationConfiguration config = parse("{}");
        assertEquals(Integer.MAX_VALUE, config.maxRunningAgents);
        assertEquals(1, config.operationDuration);
        assertEquals(0, config.maxRetries);
        assertFalse(config.detailedSchedulingLog);
        assertTrue(config.mounts.isEmpty());
        assertTrue(config.agents.isEmpty());
    }

    @Test
    public void readsMountsAndAgents(){
        SimulationConfiguration config = parse("{\"vfs\": {\"mounts\": [{\"source\": \"in\", \"target\": \"/work\", \"mode\": \"rw\"}]},"
                + " \"agents\": [{\"name\": \"A1\", \"arrival\": 2, \"priority\": 5, \"program\": \"a1.txt\"}]}");
        assertEquals(1, config.mounts.size());
        assertEquals("in", config.mounts.get(0).sourcePath);
        assertEquals("/work", config.mounts.get(0).targetPath);
        assertEquals("rw", config.mounts.get(0).mode);
        assertEquals(1, config.agents.size());
        assertEquals("A1", config.agents.get(0).name);
        assertEquals(2, config.agents.get(0).arrival);
        assertEquals(5, config.agents.get(0).priority);
        assertEquals("a1.txt", config.agents.get(0).programFile);
    }

    @Test
    public void defaultMountModeIsRo(){
        SimulationConfiguration config = parse("{\"vfs\": {\"mounts\": [{\"source\": \"in\", \"target\": \"/work\"}]}}");
        assertEquals("ro", config.mounts.get(0).mode);
    }

    @Test
    public void programCanBeArrayOfLines(){
        SimulationConfiguration config = parse("{\"agents\": [{\"name\": \"A\", \"program\": [\"THINK 1\", \"THINK 2\"]}]}");
        List<String> lines = config.agents.get(0).programLines;
        assertNotNull(lines);
        assertEquals(2, lines.size());
        assertEquals("THINK 1", lines.get(0));
        assertNull(config.agents.get(0).programFile);
        assertNull(config.agents.get(0).randomProgram);
    }

    @Test
    public void programCanBeRandomSpecification(){
        SimulationConfiguration config = parse("{\"agents\": [{\"name\": \"A\", \"program\": {\"random\": "
                + "{\"operations\": 8, \"seed\": 42, \"paths\": [\"/work/a.txt\"]}}}]}");
        AgentConfiguration.RandomProgram spec = config.agents.get(0).randomProgram;
        assertNotNull(spec);
        assertEquals(8, spec.operationCount);
        assertEquals(Long.valueOf(42L), spec.seed);
        assertEquals(1, spec.paths.size());
        assertEquals("/work/a.txt", spec.paths.get(0));
    }

    @Test
    public void randomSpecificationWithoutSeedAndPaths(){
        SimulationConfiguration config = parse("{\"agents\": [{\"name\": \"A\", \"program\": {\"random\": {\"operations\": 3}}}]}");
        AgentConfiguration.RandomProgram spec = config.agents.get(0).randomProgram;
        assertEquals(3, spec.operationCount);
        assertNull(spec.seed);
        assertNull("bez 'paths' se koriste sve datoteke iz VFS-a", spec.paths);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMaxRunningAgentsLessThanOne(){
        parse("{\"settings\": {\"max_running_agents\": 0}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeOperationDuration(){
        parse("{\"settings\": {\"operation_duration\": -5}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeRetryCount(){
        parse("{\"settings\": {\"max_lock_retries\": -1}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsDecimalNumberWhereIntegerIsExpected(){
        parse("{\"settings\": {\"max_running_agents\": 2.5}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsSettingsThatIsNotObject(){
        parse("{\"settings\": [1, 2]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsAgentsThatIsNotArray(){
        parse("{\"agents\": {\"name\": \"A\"}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMountModeThatIsNotText(){
        parse("{\"vfs\": {\"mounts\": [{\"source\": \"in\", \"target\": \"/w\", \"mode\": 1}]}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsAgentWithoutName(){
        parse("{\"agents\": [{\"arrival\": 0, \"program\": []}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsAgentWithEmptyName(){
        parse("{\"agents\": [{\"name\": \"   \", \"program\": []}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsTwoAgentsWithSameName(){
        parse("{\"agents\": [{\"name\": \"A\", \"program\": []}, {\"name\": \"A\", \"program\": []}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNegativeArrivalTime(){
        parse("{\"agents\": [{\"name\": \"A\", \"arrival\": -2, \"program\": []}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsPriorityThatIsNotNumber(){
        parse("{\"agents\": [{\"name\": \"A\", \"priority\": \"visok\", \"program\": []}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsProgramOfWrongType(){
        parse("{\"agents\": [{\"name\": \"A\", \"program\": 5}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsProgramObjectWithoutRandomKey(){
        parse("{\"agents\": [{\"name\": \"A\", \"program\": {\"operations\": 4}}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsRandomProgramWithoutOperationCount(){
        parse("{\"agents\": [{\"name\": \"A\", \"program\": {\"random\": {\"seed\": 1}}}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsRandomProgramWithZeroOperations(){
        parse("{\"agents\": [{\"name\": \"A\", \"program\": {\"random\": {\"operations\": 0}}}]}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsLogSchedulingThatIsNotBoolean(){
        parse("{\"settings\": {\"log_scheduling\": \"da\"}}");
    }
}
