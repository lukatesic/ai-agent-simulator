package model;

public final class Operation{
	
	public final OperationType type;
	public final int duration;
	public final String path;
	public final OpenMode mode;
	public final String fileHandle;
	public final String data;
	public final int lineNumber;
	
	private Operation(OperationType type, int duration, String path, OpenMode mode, String fileHandle, String data, int lineNumber){
		this.type = type;
		this.duration = duration;
		this.path = path;
		this.mode = mode;
		this.fileHandle = fileHandle;
		this.data = data;
		this.lineNumber = lineNumber;
	}
	
	public static Operation think(int duration, int lineNumber){
		return new Operation(OperationType.THINK, duration, null, null, null, null, lineNumber);
	}
	
	public static Operation open(String path, OpenMode mode, String fileHandle,int lineNumber){
		return new Operation(OperationType.OPEN, 0, path, mode, fileHandle, null, lineNumber);
	}
	
	public static Operation read(String fileHandle, int lineNumber){
		return new Operation(OperationType.READ, 0, null, null, fileHandle, null, lineNumber);
	}
	
	public static Operation write(String fileHandle, String data, int lineNumber){
		return new Operation(OperationType.WRITE, 0, null, null, fileHandle, data, lineNumber);
	}
	
	public static Operation append(String fileHandle, String data, int lineNumber){
		return new Operation(OperationType.APPEND, 0, null, null, fileHandle, data, lineNumber);
	}
	
	public static Operation close(String fileHandle, int lineNumber){
		return new Operation(OperationType.CLOSE, 0, null, null, fileHandle, null, lineNumber);
	}
	
	@Override
	public String toString(){
		switch(type){
			case THINK:  return "THINK "+ duration;
			case OPEN: return "OPEN "+path+" "+ mode.description() + " as "+ fileHandle;
			case READ:  return "READ "+ fileHandle;
			case WRITE: return "WRITE "+ fileHandle+ " \"" + data +"\"";
			case APPEND: return "APPEND "+ fileHandle+ " \"" + data +"\"";
			case CLOSE:  return "CLOSE "+ fileHandle;
			default : throw new AssertionError();
		}
	}
	
}