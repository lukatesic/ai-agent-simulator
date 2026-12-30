package configuration;

public final class MountConfiguration{
	public final String sourcePath;
	public final String targetPath;
	public final String mode;
	
	public MountConfiguration(String sourcePath, String targetPath, String mode){
		this.sourcePath = sourcePath;
		this.targetPath = targetPath;
		this.mode = mode;
	}
}