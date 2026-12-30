package configuration;

import java.util.List;

public final class AgentConfiguration{

	public static final class RandomProgram{
		public final int operationCount;
		public final Long seed;
		public final List<String> paths;

		public RandomProgram(int operationCount, Long seed, List<String> paths){
			this.operationCount = operationCount;
			this.seed = seed;
			this.paths = paths;
		}
	}

	public final String name;
	public final int arrival;
	public final int priority;
	public final String programFile;
	public final List<String> programLines;
	public final RandomProgram randomProgram;

	public AgentConfiguration(String name, int arrival, int priority, String programFile, List<String> programLines, RandomProgram randomProgram){
		this.name = name;
		this.arrival = arrival;
		this.priority = priority;
		this.programFile = programFile;
		this.programLines = programLines;
		this.randomProgram = randomProgram;
	}
}