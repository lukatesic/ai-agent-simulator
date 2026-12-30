package simulation;

import model.Agent;
import model.Operation;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class WaitGraphTest{

	private Agent agent(String name){
		return new Agent(name, 0, 1, Collections.<Operation>emptyList());
	}

	@Test
	public void emptyGraphHasNoCycle(){
		WaitGraph graph = new WaitGraph();
		Agent a1 = agent("A1");
		Agent a2 = agent("A2");
		assertNull(graph.findCycleIfAdded(a1, Collections.singletonList(a2)));
	}

	@Test
	public void detectsCycleBetweenTwoAgents(){
		WaitGraph graph = new WaitGraph();
		Agent a1 = agent("A1");
		Agent a2 = agent("A2");
		assertNull(graph.findCycleIfAdded(a1, Collections.singletonList(a2)));
		graph.setEdges(a1, Collections.singletonList(a2));
		List<Agent> cycle = graph.findCycleIfAdded(a2, Collections.singletonList(a1));
		assertNotNull(cycle);
		assertEquals(Arrays.asList(a1,a2,a1), cycle);
	}

	@Test
	public void detectsCycleOfLengthThree(){
		WaitGraph graph = new WaitGraph();
		Agent c1 = agent("C1");
		Agent c2 = agent("C2");
		Agent c3 = agent("C3");
		graph.setEdges(c1, Collections.singletonList(c2));
		graph.setEdges(c2, Collections.singletonList(c3));
		List<Agent> cycle = graph.findCycleIfAdded(c3, Collections.singletonList(c1));
		assertNotNull(cycle);
		assertEquals(Arrays.asList(c1, c2, c3, c1), cycle);
	}

	@Test
	public void noCycleWhenEdgesDoNotFormLoop(){
		WaitGraph graph = new WaitGraph();
		Agent a = agent("A");
		Agent b = agent("B");
		Agent c = agent("C");
		graph.setEdges(a, Collections.singletonList(b));
		assertNull(graph.findCycleIfAdded(c, Collections.singletonList(b)));
	}

	@Test
	public void removingEdgesPreventsFalseCycle(){
		WaitGraph graph = new WaitGraph();
		Agent a1 = agent("A1");
		Agent a2 = agent("A2");
		graph.setEdges(a1, Collections.singletonList(a2));
		assertNotNull(graph.findCycleIfAdded(a2, Collections.singletonList(a1)));
		graph.setEdges(a1, Collections.<Agent>emptyList());
		assertNull(graph.findCycleIfAdded(a2, Collections.singletonList(a1)));
	}

	@Test
	public void settingEdgesAgainOverwritesOldOnesInsteadOfAccumulating(){
		WaitGraph graph = new WaitGraph();
		Agent a = agent("A");
		Agent oldHolder = agent("Stari");
		Agent newHolder = agent("Novi");
		graph.setEdges(a, Collections.singletonList(oldHolder));
		graph.setEdges(a, Collections.singletonList(newHolder));
		assertNull("grana ka starom nosiocu je smjela nestati", graph.findCycleIfAdded(oldHolder, Collections.singletonList(a)));
		assertNotNull("grana ka novom nosiocu mora postojati", graph.findCycleIfAdded(newHolder, Collections.singletonList(a)));
	}

	@Test
	public void detectsCycleWhenAnyOfMultipleHoldersClosesLoop(){
		WaitGraph graph = new WaitGraph();
		Agent writer = agent("W");
		Agent reader1 = agent("R1");
		Agent reader2 = agent("R2");
		graph.setEdges(reader2, Collections.singletonList(writer));
		List<Agent> cycle = graph.findCycleIfAdded(writer, Arrays.asList(reader1, reader2));
		assertNotNull(cycle);
		assertEquals(Arrays.asList(reader2, writer, reader2), cycle);
	}
}