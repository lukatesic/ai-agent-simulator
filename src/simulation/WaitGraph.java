package simulation;

import model.Agent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedList;
import java.util.Collections;

public final class WaitGraph{
	private final Map<Agent, Set<Agent>> edges = new LinkedHashMap<>();
	
	public void setEdges(Agent from, Collection<Agent> to){
		if(to.isEmpty()){
			edges.remove(from);
			return;
		}
		edges.put(from, new LinkedHashSet<>(to));
	}
	
	public List<Agent> findCycleIfAdded(Agent from, List<Agent> holders){
		for(Agent holder : holders){
			List<Agent> path = findPath(holder, from);
			if(path != null){
				List<Agent> cycle = new ArrayList<>(path);
				cycle.add(holder);
				return cycle;
			}
		}
		return null;
	}
	
	private List<Agent> findPath(Agent start, Agent target){
		if(start.equals(target)){
			List<Agent> single = new ArrayList<>();
			single.add(start);
			return single;
		}
		Map<Agent, Agent> parent = new LinkedHashMap<>();
		Deque<Agent> queue = new ArrayDeque<>();
		queue.add(start);
		parent.put(start, start);
		while(!queue.isEmpty()){
			Agent current = queue.poll();
			for(Agent next : edges.getOrDefault(current, Collections.emptySet())){
				if(!parent.containsKey(next)){
					parent.put(next, current);
					if(next.equals(target)){
						LinkedList<Agent> path = new LinkedList<>();
						Agent step = next;
						while(true){
							path.addFirst(step);
							if(step.equals(start))
								break;
							step = parent.get(step);
						}
						return path;
					}
					queue.add(next);
				}
			}
		}
		return null;
	}
}