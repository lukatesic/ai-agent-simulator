package vfs;

import java.util.Map;
import java.util.LinkedHashMap;

public class VfsDirectory extends VfsNode{
	private final Map<String, VfsNode> children = new LinkedHashMap<>();
	
	public VfsDirectory(String name){
		super(name);
	}
	
	public Map<String, VfsNode> children(){
		return children;
	}
	
	public VfsNode get(String name){
		return children.get(name);
	}
	
	public void put(String name, VfsNode file){
		children.put(name, file);
	}
}