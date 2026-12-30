package configuration;

import model.OpenMode;
import model.Operation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class RandomProgramGenerator{

	private static final class OpenHandle{
		final String path;
		final OpenMode mode;

		OpenHandle(String path, OpenMode mode){
			this.path = path;
			this.mode = mode;
		}
	}

	private RandomProgramGenerator() {}

	public static List<Operation> generate(Random rnd, List<String> readPaths, List<String> writePaths, int operationCount){
		if(readPaths.isEmpty() && writePaths.isEmpty())
			throw new IllegalArgumentException("Potrebna je bar jedna VFS putanja za slucajno generisanje programa");
		List<Operation> ops = new ArrayList<>();
		Map<String, OpenHandle> openHandles = new LinkedHashMap<>();
		int counter = 0;
		int line = 1;
		int i = 0;
		while(ops.size() < operationCount){
			boolean shouldOpen = openHandles.isEmpty() || rnd.nextInt(3) == 0;
			if(shouldOpen){
				OpenMode mode = chooseMode(rnd, writePaths.isEmpty());
				List<String> sourcePaths = (mode == OpenMode.READ) ? readPaths : writePaths;
				String path = chooseUnopenedPath(rnd, sourcePaths, openHandles);
				if(path != null){
					String handle = "h" + (counter++);
					ops.add(Operation.open(path, mode, handle, line++));
					openHandles.put(handle, new OpenHandle(path, mode));
					continue;
				}
				if(openHandles.isEmpty())
					break;
			}
			String handle = chooseRandom(rnd, openHandles.keySet());
			OpenMode mode = openHandles.get(handle).mode;
			switch(mode){
				case READ:
					ops.add(Operation.read(handle, line++));
					break;
				case WRITE:
					ops.add(Operation.write(handle, "data-" + i, line++));
					break;
				case APPEND:
					ops.add(Operation.append(handle, "data-" + i + "\n", line++));
					break;
			}
			if(ops.size() < operationCount && rnd.nextInt(4) == 0){
				ops.add(Operation.close(handle, line++));
				openHandles.remove(handle);
			}
			if(ops.size() < operationCount && rnd.nextInt(5) == 0){
				ops.add(Operation.think(1 + rnd.nextInt(3), line++));
			}
			i++;
		}
		for(String handle : new ArrayList<>(openHandles.keySet())){
			ops.add(Operation.close(handle, line++));
		}
		return ops;
	}

	private static OpenMode chooseMode(Random rnd, boolean readOnlyAllowed){
		if(readOnlyAllowed)
			return OpenMode.READ;
		return OpenMode.values()[rnd.nextInt(OpenMode.values().length)];
	}

	private static String chooseUnopenedPath(Random rnd, List<String> paths, Map<String, OpenHandle> openHandles){
		List<String> available = new ArrayList<>();
		for(String p : paths){
			boolean alreadyOpen = false;
			for(OpenHandle o : openHandles.values()){
				if(o.path.equals(p)){
					alreadyOpen = true;
					break;
				}
			}
			if(!alreadyOpen)
				available.add(p);
		}
		if(available.isEmpty())
			return null;
		return available.get(rnd.nextInt(available.size()));
	}

	private static String chooseRandom(Random rnd, Collection<String> values){
		int idx = rnd.nextInt(values.size());
		int i = 0;
		for(String v : values){
			if(i == idx)
				return v;
			i++;
		}
		throw new IllegalStateException("Nedostizno");
	}
}