package vfs;

public abstract class VfsNode{
	protected final String name;
	
	public VfsNode(String name){
		this.name = name;
	}
	
	public String getName(){
		return name;
	}
}