import configuration.AgentConfiguration;
import configuration.Json;
import configuration.MountConfiguration;
import configuration.ProgramParser;
import configuration.RandomProgramGenerator;
import configuration.SimulationConfiguration;
import simulation.Simulation;
import simulation.SimulationReport;
import model.Agent;
import model.Operation;
import vfs.VirtualFileSystem;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.ArrayList;
import java.util.Random;

public final class Main{
	public static void main(String[] args){
		System.setOut(new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8));
		System.setErr(new java.io.PrintStream(System.err, true, StandardCharsets.UTF_8));
		if(args.length < 1){
			System.err.println("Greška: Nije navedena konfiguraciona datoteka.");
			System.exit(1);
			return;
		}
		try{
			Path configurationPath = Paths.get(args[0]);
			String jsonText = new String(Files.readAllBytes(configurationPath), StandardCharsets.UTF_8);
			Object root = Json.parse(jsonText);
			String baseDir = configurationPath.toAbsolutePath().getParent() != null ? configurationPath.toAbsolutePath().getParent().toString() : ".";
			SimulationConfiguration configuration = SimulationConfiguration.fromJson(root, baseDir);
			VirtualFileSystem vfs = new VirtualFileSystem();
			for(MountConfiguration m : configuration.mounts){
				vfs.mount(m, baseDir);
			}
			List<Agent> agents = new ArrayList<>();
			for(AgentConfiguration agentConfig : configuration.agents){
				List<Operation> program;
				if(agentConfig.randomProgram != null){
					program = generateRandomProgram(agentConfig, configuration, vfs);
				}
				else{
					List<String> lines;
					if(agentConfig.programFile != null){
						Path p = Paths.get(agentConfig.programFile);
						if(!p.isAbsolute())
							p = Paths.get(baseDir).resolve(p);
						lines = Files.readAllLines(p, StandardCharsets.UTF_8);
					}
					else if(agentConfig.programLines != null){
						lines = agentConfig.programLines;
					}
					else{
						throw new IllegalArgumentException("Agent '"+agentConfig.name+"' nema definisan program (ni 'program' fajl, ni inline linije, ni 'random' specifikacija)");
					}
					program = ProgramParser.parseLines(lines);
				}
				agents.add(new Agent(agentConfig.name, agentConfig.arrival, agentConfig.priority, program));
			}
			Simulation simulation = new Simulation(agents, vfs, configuration.maxRunningAgents, configuration.operationDuration, configuration.maxRetries, configuration.detailedSchedulingLog);
			SimulationReport report = simulation.run();
			String output = report.generate();
			System.out.println(output);
			if(args.length >= 2){
				Files.write(Paths.get(args[1]), output.getBytes(StandardCharsets.UTF_8));
			}
		}catch(IOException e){
			System.err.println("Greška pri čitanju/pisanju datoteke: "+e.getMessage());
			System.exit(2);
		}catch(RuntimeException e) {
			System.err.println("Greška u konfiguraciji ili izvršavanju: "+e.getMessage());
			System.exit(3);
		}
	}

	private static List<Operation> generateRandomProgram(AgentConfiguration agentConfig, SimulationConfiguration configuration, VirtualFileSystem vfs){
		AgentConfiguration.RandomProgram spec = agentConfig.randomProgram;
		List<String> allPaths = vfs.listAllFilePaths();
		List<String> readPaths = new ArrayList<>();
		if(spec.paths == null){
			readPaths.addAll(allPaths);
		}
		else{
			for(String p : spec.paths){
				String normalized = VirtualFileSystem.normalizeAbsolutePath(p);
				if(!allPaths.contains(normalized)){
					throw new IllegalArgumentException("Agent '"+agentConfig.name+"': putanja '"+p+"' iz 'random.paths' ne postoji u VFS-u");
				}
				readPaths.add(normalized);
			}
		}
		if(readPaths.isEmpty()){
			throw new IllegalArgumentException("Agent '"+agentConfig.name+"': VFS ne sadrzi nijednu datoteku, pa se slucajan program ne moze generisati");
		}
		List<String> writePaths = new ArrayList<>();
		for(String p : readPaths){
			if(Boolean.TRUE.equals(vfs.allowsWriteForPath(p)))
				writePaths.add(p);
		}
		long seed;
		if(spec.seed != null){
			seed = spec.seed.longValue();
		}
		else{
			String key = agentConfig.name != null ? agentConfig.name : "";
			seed = configuration.baseSeed * 31L + key.hashCode();
		}
		return RandomProgramGenerator.generate(new Random(seed), readPaths, writePaths, spec.operationCount);
	}
}