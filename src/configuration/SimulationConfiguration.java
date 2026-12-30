package configuration;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SimulationConfiguration{
	public final int maxRunningAgents;
	public final int operationDuration;
	public final int maxRetries;
	public final long baseSeed;
	public final boolean detailedSchedulingLog;
	public final List<MountConfiguration> mounts;
	public final List<AgentConfiguration> agents;
	public final String baseDir;

	private SimulationConfiguration(int maxRunningAgents, int operationDuration, int maxRetries, long baseSeed, boolean detailedSchedulingLog, List<MountConfiguration> mounts, List<AgentConfiguration> agents, String baseDir){
		this.maxRunningAgents = maxRunningAgents;
		this.operationDuration = operationDuration;
		this.maxRetries = maxRetries;
		this.baseSeed = baseSeed;
		this.detailedSchedulingLog = detailedSchedulingLog;
		this.mounts = mounts;
		this.agents = agents;
		this.baseDir = baseDir;
	}

	public static SimulationConfiguration fromJson(Object root, String baseDir){
		Map<String, Object> map = asObject(root, "Korijenski element JSON specifikacije");
		int maxRunning = Integer.MAX_VALUE;
		int opDuration = 1;
		int maxRetries = 0;
		long baseSeed = 0L;
		boolean detailedLog = false;
		Object settingsObj = map.get("settings");
		if(settingsObj != null){
			Map<String, Object> settings = asObject(settingsObj, "Polje 'settings'");
			if(settings.get("max_running_agents") != null){
				maxRunning = asInt(settings.get("max_running_agents"), "Postavka 'max_running_agents'");
				if(maxRunning < 1){
					throw new IllegalArgumentException("Postavka 'max_running_agents' mora biti bar 1 (dobijeno: "+ maxRunning +"); izostavite je ako zelite neogranicen broj");
				}
			}
			if(settings.get("operation_duration") != null){
				opDuration = asInt(settings.get("operation_duration"), "Postavka 'operation_duration'");
				if(opDuration < 1){
					throw new IllegalArgumentException("Postavka 'operation_duration' mora biti bar 1 (dobijeno: "+ opDuration +")");
				}
			}
			if(settings.get("max_lock_retries") != null){
				maxRetries = asInt(settings.get("max_lock_retries"), "Postavka 'max_lock_retries'");
				if(maxRetries < 0){
					throw new IllegalArgumentException("Postavka 'max_lock_retries' ne moze biti negativna (dobijeno: "+ maxRetries +")");
				}
			}
			if(settings.get("random_seed") != null){
				baseSeed = asLong(settings.get("random_seed"), "Postavka 'random_seed'");
			}
			if(settings.get("log_scheduling") != null){
				detailedLog = asBoolean(settings.get("log_scheduling"), "Postavka 'log_scheduling'");
			}
		}

		List<MountConfiguration> mounts = new ArrayList<>();
		Object vfsObj = map.get("vfs");
		if(vfsObj != null){
			Map<String, Object> vfs = asObject(vfsObj, "Polje 'vfs'");
			Object mountsObj = vfs.get("mounts");
			if(mountsObj != null){
				List<Object> list = asArray(mountsObj, "Polje 'vfs.mounts'");
				for(int i = 0; i < list.size(); i++){
					String description = "Mount broj "+ (i+1);
					Map<String, Object> m = asObject(list.get(i), description);
					String sourcePath = m.get("source") != null ? asText(m.get("source"), description + ", polje 'source'") : null;
					String targetPath = m.get("target") != null ? asText(m.get("target"), description + ", polje 'target'") : null;
					String mode = m.get("mode") != null ? asText(m.get("mode"), description + ", polje 'mode'") : "ro";
					mounts.add(new MountConfiguration(sourcePath, targetPath, mode));
				}
			}
		}

		List<AgentConfiguration> agents = new ArrayList<>();
		Set<String> seenNames = new LinkedHashSet<>();
		Object agentObj = map.get("agents");
		if(agentObj != null){
			List<Object> list = asArray(agentObj, "Polje 'agents'");
			for(int i = 0; i < list.size(); i++){
				Map<String, Object> a = asObject(list.get(i), "Agent broj "+ (i+1));
				if(a.get("name") == null){
					throw new IllegalArgumentException("Agent broj "+ (i+1) +" nema obavezno polje 'name'");
				}
				String name = asText(a.get("name"), "Agent broj "+ (i+1) +", polje 'name'").trim();
				if(name.isEmpty()){
					throw new IllegalArgumentException("Agent broj "+ (i+1) +" ima prazno polje 'name'");
				}
				if(!seenNames.add(name)){
					throw new IllegalArgumentException("Dva agenta imaju isti naziv '"+ name +"'; nazivi moraju biti jedinstveni jer se koriste u dnevniku i izvjestaju");
				}
				String agentDescription = "Agent '"+ name +"'";
				int arrival = 0;
				if(a.get("arrival") != null){
					arrival = asInt(a.get("arrival"), agentDescription + ", polje 'arrival'");
					if(arrival < 0){
						throw new IllegalArgumentException(agentDescription + " ima negativno vrijeme dolaska ('arrival' = "+ arrival +")");
					}
				}
				int priority = a.get("priority") != null ? asInt(a.get("priority"), agentDescription + ", polje 'priority'") : 0;
				String programFile = null;
				List<String> programLines = null;
				AgentConfiguration.RandomProgram randomProgram = null;
				Object program = a.get("program");
				if(program instanceof String){
					programFile = (String) program;
				}else if(program instanceof List){
					programLines = new ArrayList<>();
					for(Object line : asArray(program, agentDescription + ", polje 'program'")){
						programLines.add(String.valueOf(line));
					}
				}else if(program instanceof Map){
					randomProgram = parseRandomProgram(name, asObject(program, agentDescription + ", polje 'program'"));
				} else if(program != null){
					throw new IllegalArgumentException("Polje 'program' agenta '"+ name +"' mora biti putanja (string), niz linija ili objekat sa 'random' specifikacijom, a dobijeno je: "+ describeValue(program));
				}
				agents.add(new AgentConfiguration(name, arrival, priority, programFile, programLines, randomProgram));
			}
		}
		return new SimulationConfiguration(maxRunning, opDuration, maxRetries, baseSeed, detailedLog, mounts, agents, baseDir);
	}

	private static AgentConfiguration.RandomProgram parseRandomProgram(String agentName, Map<String, Object> program){
		String description = "Slucajan program agenta '"+ agentName +"'";
		Object randomObj = program.get("random");
		if(randomObj == null){
			throw new IllegalArgumentException("Polje 'program' agenta '"+ agentName +"' zadato kao objekat mora sadrzati objekat 'random', npr. {\"random\": {\"operations\": 8}}");
		}
		Map<String, Object> random = asObject(randomObj, description + ", polje 'random'");
		if(random.get("operations") == null){
			throw new IllegalArgumentException(description + " mora imati 'operations' (broj operacija koje se generisu)");
		}
		int operationCount = asInt(random.get("operations"), description + ", polje 'operations'");
		if(operationCount <= 0){
			throw new IllegalArgumentException(description + " ima 'operations' = "+ operationCount +", a mora biti veci od nule");
		}
		Long seed = random.get("seed") != null ? Long.valueOf(asLong(random.get("seed"), description + ", polje 'seed'")) : null;
		List<String> paths = null;
		Object pathsObj = random.get("paths");
		if(pathsObj != null){
			paths = new ArrayList<>();
			for(Object p : asArray(pathsObj, description + ", polje 'paths'")){
				paths.add(asText(p, description + ", stavka u 'paths'"));
			}
			if(paths.isEmpty()){
				throw new IllegalArgumentException(description + " ima prazan niz 'paths'");
			}
		}
		return new AgentConfiguration.RandomProgram(operationCount, seed, paths);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> asObject(Object value, String fieldDescription){
		if(!(value instanceof Map)){
			throw new IllegalArgumentException(fieldDescription + " mora biti JSON objekat, a dobijeno je: "+ describeValue(value));
		}
		return (Map<String, Object>) value;
	}

	@SuppressWarnings("unchecked")
	private static List<Object> asArray(Object value, String fieldDescription){
		if(!(value instanceof List)){
			throw new IllegalArgumentException(fieldDescription + " mora biti JSON niz, a dobijeno je: "+ describeValue(value));
		}
		return (List<Object>) value;
	}

	private static String asText(Object value, String fieldDescription){
		if(!(value instanceof String)){
			throw new IllegalArgumentException(fieldDescription + " mora biti tekst, a dobijeno je: "+ describeValue(value));
		}
		return (String) value;
	}

	private static int asInt(Object value, String fieldDescription){
		long number = asLong(value, fieldDescription);
		if(number < Integer.MIN_VALUE || number > Integer.MAX_VALUE){
			throw new IllegalArgumentException(fieldDescription + " je van dozvoljenog opsega cijelih brojeva: "+ number);
		}
		return (int) number;
	}

	private static long asLong(Object value, String fieldDescription){
		if(!(value instanceof Number)){
			throw new IllegalArgumentException(fieldDescription + " mora biti broj, a dobijeno je: "+ describeValue(value));
		}
		Number number = (Number) value;
		if(number instanceof Double || number instanceof Float){
			double d = number.doubleValue();
			if(d != Math.rint(d) || Double.isInfinite(d) || Double.isNaN(d)){
				throw new IllegalArgumentException(fieldDescription + " mora biti cio broj, a dobijeno je: "+ number);
			}
		}
		return number.longValue();
	}

	private static boolean asBoolean(Object value, String fieldDescription){
		if(!(value instanceof Boolean)){
			throw new IllegalArgumentException(fieldDescription + " mora biti true ili false, a dobijeno je: "+ describeValue(value));
		}
		return ((Boolean) value).booleanValue();
	}

	private static String describeValue(Object value){
		if(value == null)
			return "null";
		if(value instanceof String)
			return "tekst \""+ value +"\"";
		if(value instanceof Boolean)
			return "logicka vrijednost "+ value;
		if(value instanceof List)
			return "niz";
		if(value instanceof Map)
			return "objekat";
		return String.valueOf(value);
	}
}