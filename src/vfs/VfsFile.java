package vfs;

public final class VfsFile extends VfsNode{
	private String content;
	private final boolean writeAllowed;
	private final FileLock lock = new FileLock();
	
	public VfsFile(String name, String initialContent, boolean writeAllowed){
		super(name);
		this.content = initialContent == null ? "" : initialContent;
		this.writeAllowed = writeAllowed;
	}
	
	public boolean allowsWrite(){
		return writeAllowed;
	}
	
	public FileLock lock(){
		return lock;
	}
	
	public String read(){
		return content;
	}
	
	public void write(String newContent){
		this.content = newContent == null ? "" : newContent;
	}
	
	public void append(String extra){
		if(extra != null)
			this.content = this.content + extra;
	}
}