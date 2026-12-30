package vfs;

import configuration.MountConfiguration;
import org.junit.Before;
import org.junit.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class VirtualFileSystemTest{
	private Path tempDir;

	@Before
	public void setUp() throws IOException{
		tempDir = Files.createTempDirectory("vfs-test");
	}

	private void write(String relativePath, String content) throws IOException{
		Path p = tempDir.resolve(relativePath);
		Files.createDirectories(p.getParent());
		Files.write(p, content.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void mountsSingleFileAndReadsContent() throws IOException{
		write("a.txt", "zdravo svijete");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.resolve("a.txt").toString(), "/shared/a.txt", "ro"), null);
		assertEquals("zdravo svijete", vfs.getContent("/shared/a.txt"));
		assertNotNull(vfs.resolveFile("/shared/a.txt"));
		assertFalse(vfs.resolveFile("/shared/a.txt").allowsWrite());
	}

	@Test
	public void mountsWholeDirectoryRecursively() throws IOException{
		write("x.txt", "x");
		write("nested/y.txt", "y");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		assertEquals("x", vfs.getContent("/work/x.txt"));
		assertEquals("y", vfs.getContent("/work/nested/y.txt"));
		assertTrue(vfs.resolveFile("/work/nested/y.txt").allowsWrite());
		List<String> all = vfs.listAllFilePaths();
		assertTrue(all.contains("/work/x.txt"));
		assertTrue(all.contains("/work/nested/y.txt"));
	}

	@Test
	public void nonexistentPathReturnsNullFromResolveFile() throws IOException{
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		assertNull(vfs.resolveFile("/work/ne_postoji.txt"));
	}

	@Test
	public void allowsWriteForPathReturnsCorrectValueForRoRwAndOutsideMount() throws IOException{
		write("shared/doc.txt", "sadrzaj");
		write("work/f.txt", "sadrzaj");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.resolve("shared").toString(), "/shared", "ro"), null);
		vfs.mount(new MountConfiguration(tempDir.resolve("work").toString(), "/work", "rw"), null);
		assertEquals(Boolean.FALSE, vfs.allowsWriteForPath("/shared/novi.txt"));
		assertEquals(Boolean.TRUE, vfs.allowsWriteForPath("/work/novi.txt"));
		assertNull(vfs.allowsWriteForPath("/nepoznato/novi.txt"));
	}

	@Test
	public void createNewCreatesEmptyWritableFile() throws IOException{
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		VfsFile created = vfs.createNew("/work/nov.txt", true);
		assertEquals("", created.read());
		assertTrue(created.allowsWrite());
		assertEquals("", vfs.getContent("/work/nov.txt"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void resolveFileThrowsIfPathIsDirectory() throws IOException{
		write("nested/y.txt", "y");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		vfs.resolveFile("/work/nested");
	}

	@Test(expected = IllegalArgumentException.class)
	public void rejectsMountingFileAtRootPath() throws IOException{
		write("a.txt", "sadrzaj");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.resolve("a.txt").toString(), "/", "ro"), null);
	}

	@Test
	public void allowsMountingDirectoryAtRootPath() throws IOException{
		write("a.txt", "korijen");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/", "rw"), null);
		assertEquals("korijen", vfs.getContent("/a.txt"));
	}

	@Test
	public void doubleSlashesInTargetDoNotMakeFileInaccessible() throws IOException{
		write("x.txt", "sadrzaj");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work//sub", "ro"), null);
		assertEquals("sadrzaj", vfs.getContent("/work/sub/x.txt"));
		assertEquals("sadrzaj", vfs.getContent("/work//sub/x.txt"));
		assertEquals(Collections.singletonList("/work/sub/x.txt"), vfs.listAllFilePaths());
	}

	@Test(expected = IllegalArgumentException.class)
	public void reportsCollisionOfTwoMountsAtSameVfsPath() throws IOException{
		write("k1/isti.txt", "prvi");
		write("k2/isti.txt", "drugi");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.resolve("k1").toString(), "/w", "ro"), null);
		vfs.mount(new MountConfiguration(tempDir.resolve("k2").toString(), "/w", "rw"), null);
	}

	@Test
	public void mountsAtSameTargetWorkWithoutCollision() throws IOException{
		write("k1/prvi.txt", "jedan");
		write("k2/drugi.txt", "dva");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.resolve("k1").toString(), "/w", "ro"), null);
		vfs.mount(new MountConfiguration(tempDir.resolve("k2").toString(), "/w", "rw"), null);
		assertEquals("jedan", vfs.getContent("/w/prvi.txt"));
		assertEquals("dva", vfs.getContent("/w/drugi.txt"));
		assertEquals("za nove datoteke vazi mod posljednjeg mounta", Boolean.TRUE, vfs.allowsWriteForPath("/w/nova.txt"));
	}

	@Test
	public void nestedMountsRespectLongestPrefix() throws IOException{
		write("ro/r.txt", "ro");
		write("rw/w.txt", "rw");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.resolve("ro").toString(), "/data", "ro"), null);
		vfs.mount(new MountConfiguration(tempDir.resolve("rw").toString(), "/data/sub", "rw"), null);
		assertEquals(Boolean.FALSE, vfs.allowsWriteForPath("/data/novi.txt"));
		assertEquals(Boolean.TRUE, vfs.allowsWriteForPath("/data/sub/novi.txt"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void doesNotCreateFileThroughExistingFile() throws IOException{
		write("x.txt", "x");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		vfs.createNew("/work/x.txt/dublje.txt", true);
	}

	@Test(expected = IllegalArgumentException.class)
	public void doesNotCreateFileOverExistingOne() throws IOException{
		write("x.txt", "x");
		VirtualFileSystem vfs = new VirtualFileSystem();
		vfs.mount(new MountConfiguration(tempDir.toString(), "/work", "rw"), null);
		vfs.createNew("/work/x.txt", true);
	}

	@Test(expected = IllegalArgumentException.class)
	public void mountWithoutSourceReportsError() throws IOException{
		new VirtualFileSystem().mount(new MountConfiguration(null, "/work", "rw"), null);
	}

	@Test(expected = IllegalArgumentException.class)
	public void mountWithoutTargetReportsError() throws IOException{
		new VirtualFileSystem().mount(new MountConfiguration(tempDir.toString(), "   ", "rw"), null);
	}

	@Test(expected = IllegalArgumentException.class)
	public void unknownMountModeReportsError() throws IOException{
		new VirtualFileSystem().mount(new MountConfiguration(tempDir.toString(), "/work", "rwx"), null);
	}
}