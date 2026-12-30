package model;

public enum OpenMode{
	READ, WRITE, APPEND;
	
	public static OpenMode parse(String s){
		switch(s.toLowerCase()){
			case "read": return READ;
			case "write" : return WRITE;
			case "append" : return APPEND;
			default:
				throw new IllegalArgumentException("Nepoznati mod otvaranja '" + s +"' (ocekivano: read, write ili append)");
		}
	}
	
	public String description(){
		switch(this){
			case READ: return "read";
			case WRITE : return "write";
			case APPEND : return "append";
			default : throw new AssertionError();
		}
	}
	
	public boolean isExclusive(){
		return this == WRITE || this == APPEND;
	}
} 