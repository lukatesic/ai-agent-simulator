package vfs;

import configuration.MountConfiguration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class VirtualFileSystem{

	private static final class MountRecord{
		final String targetPath;
		final boolean writeAllowed;

		MountRecord(String targetPath, boolean writeAllowed){
			this.targetPath = targetPath;
			this.writeAllowed = writeAllowed;
		}
	}

	private final VfsDirectory root = new VfsDirectory("");
	private final List<MountRecord> mountHistory = new ArrayList<>();
	private final Map<String, String> fileSources = new LinkedHashMap<>();

	public void mount(MountConfiguration configuration, String baseDirectory) throws IOException{
		String modeStr = configuration.mode == null ? "ro" : configuration.mode.trim().toLowerCase();
		boolean writeAllowed;
		if(modeStr.equals("rw"))
			writeAllowed = true;
		else if(modeStr.equals("ro"))
			writeAllowed = false;
		else
			throw new IllegalArgumentException("Nepoznat mod mountovanja '"+ configuration.mode + "' (ocekivano ro ili rw)");

		if(configuration.sourcePath == null || configuration.sourcePath.trim().isEmpty()){
			throw new IllegalArgumentException("Mount nema definisan 'source' (stvarna datoteka ili direktorijum)");
		}
		if(configuration.targetPath == null || configuration.targetPath.trim().isEmpty()){
			throw new IllegalArgumentException("Mount izvora '"+ configuration.sourcePath +"' nema definisan 'target' (apsolutna putanja u VFS-u)");
		}
		Path sourcePath = Paths.get(configuration.sourcePath);
		if(!sourcePath.isAbsolute() && baseDirectory != null){
			sourcePath = Paths.get(baseDirectory).resolve(sourcePath);
		}
		sourcePath = sourcePath.normalize();
		String targetPath = normalizeAbsolutePath(configuration.targetPath);
		String mountDescription = configuration.sourcePath + " -> " + targetPath;
		if(Files.isDirectory(sourcePath)){
			mountDirectory(sourcePath, targetPath, writeAllowed, mountDescription);
		}else if(Files.isRegularFile(sourcePath)){
			if(targetPath.equals("/")){
				throw new IllegalArgumentException("Mount datoteke '"+ sourcePath +"' ne moze imati target \"/\" - target mora sadrzati i naziv datoteke, npr. \"/shared/a.txt\"");
			}
			mountFile(sourcePath, targetPath, writeAllowed, mountDescription);
		}else{
			throw new IOException("Izvor mounta ne postoji (ni datoteka ni direktorijum): "+ sourcePath);
		}
		mountHistory.add(new MountRecord(targetPath, writeAllowed));
	}

	private void mountDirectory(Path sourceDir, String targetPath, boolean writeAllowed, String mountDescription) throws IOException{
		List<Path> files = new ArrayList<>();
		try(Stream<Path> stream = Files.walk(sourceDir)){
			stream.filter(Files::isRegularFile).forEach(files::add);
		}
		for(Path file : files){
			String sourcePath = sourceDir.relativize(file).toString().replace('\\', '/');
			String vfsPath = joinPath(targetPath, sourcePath);
			mountFile(file, vfsPath, writeAllowed, mountDescription);
		}
	}

	private void mountFile(Path sourceFile, String vfsPath, boolean writeAllowed, String mountDescription) throws IOException{
		String path = normalizeAbsolutePath(vfsPath);
		String existingMount = fileSources.get(path);
		if(existingMount != null){
			throw new IllegalArgumentException("Kolizija mountova na VFS putanji '"+ path +"': datoteku vec obezbjedjuje mount ("+ existingMount +"), a sada je mountuje i ("+ mountDescription +")");
		}
		String content = new String(Files.readAllBytes(sourceFile), StandardCharsets.UTF_8);
		createFile(path, content, writeAllowed);
		fileSources.put(path, mountDescription);
	}

	private void createFile(String absolutePath, String content, boolean writeAllowed){
		String[] parts = splitPath(absolutePath);
		if(parts.length == 0){
			throw new IllegalArgumentException("Nije moguce kreirati datoteku na korijenskoj putanji \"/\" - putanja mora sadrzati naziv datoteke");
		}
		String fullPath = normalizeAbsolutePath(absolutePath);
		VfsDirectory dir = root;
		for(int i=0; i<parts.length-1; i++){
			dir = getOrCreateDir(dir, parts[i], fullPath);
		}
		String fileName = parts[parts.length-1];
		VfsNode existing = dir.get(fileName);
		if(existing instanceof VfsDirectory){
			throw new IllegalArgumentException("na putanji '"+ fullPath +"' vec postoji direktorijum, pa se tu ne moze kreirati datoteka");
		}
		if(existing != null){
			throw new IllegalArgumentException("datoteka '"+ fullPath +"' vec postoji u VFS-u");
		}
		dir.put(fileName, new VfsFile(fileName, content, writeAllowed));
	}

	private VfsDirectory getOrCreateDir(VfsDirectory parent, String name, String fullPath){
		VfsNode existing = parent.get(name);
		if(existing instanceof VfsDirectory)
			return (VfsDirectory)existing;
		if(existing != null){
			throw new IllegalArgumentException("putanja '"+ fullPath +"' prolazi kroz '"+ name +"' sto je datoteka, a ne direktorijum");
		}
		VfsDirectory created = new VfsDirectory(name);
		parent.put(name, created);
		return created;
	}

	public VfsNode resolve(String absolutePath){
		String[] parts = splitPath(absolutePath);
		VfsNode current = root;
		for(String part : parts){
			if(part.isEmpty())
				continue;
			if(!(current instanceof VfsDirectory))
				return null;
			current = ((VfsDirectory) current).get(part);
			if(current == null)
				return null;
		}
		return current;
	}

	public VfsFile resolveFile(String absolutePath){
		VfsNode node = resolve(absolutePath);
		if(node == null)
			return null;
		if(!(node instanceof VfsFile)){
			throw new IllegalArgumentException("Putanja je direktorijum a ne datoteka: "+ absolutePath);
		}
		return (VfsFile)node;
	}

	public Boolean allowsWriteForPath(String absolutePath){
		String p = normalizeAbsolutePath(absolutePath);
		MountRecord best = null;
		for(MountRecord m : mountHistory){
			String prefix = m.targetPath.equals("/") ? "/" : m.targetPath + "/";
			if(p.equals(m.targetPath) || p.startsWith(prefix)){
				if(best == null || m.targetPath.length() >= best.targetPath.length())
					best = m;
			}
		}
		return best != null ? best.writeAllowed : null;
	}

	public VfsFile createNew(String absolutePath, boolean writeAllowed){
		createFile(absolutePath, "", writeAllowed);
		return resolveFile(absolutePath);
	}

	public List<VfsFile> allFiles(){
		List<VfsFile> result = new ArrayList<>();
		collectFiles(root, result);
		return result;
	}

	private void collectFiles(VfsNode node, List<VfsFile> output){
		if(node instanceof VfsFile){
			output.add((VfsFile)node);
		}else if(node instanceof VfsDirectory){
			for(VfsNode child : ((VfsDirectory) node).children().values())
				collectFiles(child, output);
		}
	}

	public List<String> listAllFilePaths(){
		List<String> result = new ArrayList<>();
		collectPaths(root, "", result);
		Collections.sort(result);
		return result;
	}

	private void collectPaths(VfsNode node, String path, List<String> output){
		if(node instanceof VfsFile){
			output.add(path);
		}else if(node instanceof VfsDirectory){
			for(Map.Entry<String, VfsNode> e : ((VfsDirectory) node).children().entrySet()){
				collectPaths(e.getValue(), path + "/"+ e.getKey(), output);
			}
		}
	}

	public String getContent(String absolutePath){
		VfsFile f = resolveFile(absolutePath);
		return f != null ? f.read() : null;
	}

	public static String normalizeAbsolutePath(String p){
		if(p == null || p.isEmpty())
			p = "/";
		if(!p.startsWith("/"))
			p = "/" + p;
		while(p.length() > 1 && p.endsWith("/"))
			p = p.substring(0, p.length() - 1);
		return p;
	}

	private static String joinPath(String base, String sourcePath){
		String b = normalizeAbsolutePath(base);
		if(b.equals("/"))
			return "/" + sourcePath;
		return b + "/" + sourcePath;
	}

	private static String[] splitPath(String absolutePath){
		String p = normalizeAbsolutePath(absolutePath);
		if(p.equals("/"))
			return new String[0];
		List<String> parts = new ArrayList<>();
		for(String part : p.substring(1).split("/")){
			if(!part.isEmpty())
				parts.add(part);
		}
		return parts.toArray(new String[0]);
	}
}