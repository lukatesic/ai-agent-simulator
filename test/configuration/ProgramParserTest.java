package configuration;

import model.Operation;
import model.OperationType;
import model.OpenMode;
import org.junit.Test;
import java.util.Arrays;
import java.util.List;
import static org.junit.Assert.*;

public class ProgramParserTest{

	@Test
	public void parsesAllOperationTypes(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList(
				"THINK 3",
				"OPEN /shared/a.txt read as f",
				"READ f",
				"CLOSE f",
				"OPEN /work/result.txt append as out",
				"APPEND out \"agent A\"",
				"CLOSE out"
		));

		assertEquals(7, ops.size());

		assertEquals(OperationType.THINK, ops.get(0).type);
		assertEquals(3, ops.get(0).duration);

		assertEquals(OperationType.OPEN, ops.get(1).type);
		assertEquals("/shared/a.txt", ops.get(1).path);
		assertEquals(OpenMode.READ, ops.get(1).mode);
		assertEquals("f", ops.get(1).fileHandle);

		assertEquals(OperationType.READ, ops.get(2).type);
		assertEquals("f", ops.get(2).fileHandle);

		assertEquals(OperationType.CLOSE, ops.get(3).type);

		assertEquals(OperationType.OPEN, ops.get(4).type);
		assertEquals(OpenMode.APPEND, ops.get(4).mode);

		assertEquals(OperationType.APPEND, ops.get(5).type);
		assertEquals("out", ops.get(5).fileHandle);
		assertEquals("agent A", ops.get(5).data);
	}

	@Test
	public void skipsEmptyLinesAndComments(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList(
				"",
				"  ",
				"# ovo je komentar",
				"THINK 1 # komentar iza naredbe",
				""
		));
		assertEquals(1, ops.size());
		assertEquals(OperationType.THINK, ops.get(0).type);
		assertEquals(1, ops.get(0).duration);
	}

	@Test
	public void correctlyTokenizesEscapeSequencesInQuotes(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList(
				"OPEN /work/b.txt write as b",
				"APPEND b \"prva\\ndruga\""
		));
		Operation append = ops.get(1);
		assertEquals("prva\ndruga", append.data);
	}

	@Test
	public void lineNumberIsRecordedCorrectly(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList(
				"THINK 1",
				"",
				"THINK 2"
		));
		assertEquals(1, ops.get(0).lineNumber);
		assertEquals(3, ops.get(1).lineNumber);
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnUnknownOperation(){
		ProgramParser.parseLines(Arrays.asList("JUMP negdje"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnWrongArgumentCount(){
		ProgramParser.parseLines(Arrays.asList("THINK"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnOpenWithoutAs(){
		ProgramParser.parseLines(Arrays.asList("OPEN /a.txt read f"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnUnclosedQuote(){
		ProgramParser.parseLines(Arrays.asList("OPEN /a.txt write as a", "WRITE a \"nezavrseno"));
	}

	@Test
	public void commentIsNotStrippedInsideEscapedQuote(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList(
				"OPEN /work/b.txt write as b",
				"APPEND b \"kaze \\\" # ovo nije komentar\""
		));
		assertEquals(2, ops.size());
		assertEquals("kaze \" # ovo nije komentar", ops.get(1).data);
	}

	@Test
	public void commentIsStrippedWhenOutsideQuotes(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList(
				"OPEN /work/b.txt write as b   # komentar",
				"APPEND b \"podaci\" # jos jedan"
		));
		assertEquals(2, ops.size());
		assertEquals("b", ops.get(0).fileHandle);
		assertEquals("podaci", ops.get(1).data);
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnNegativeThinkDuration(){
		ProgramParser.parseLines(Arrays.asList("THINK -3"));
	}

	@Test
	public void acceptsThinkZero(){
		List<Operation> ops = ProgramParser.parseLines(Arrays.asList("THINK 0"));
		assertEquals(0, ops.get(0).duration);
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnEmptyHandleName(){
		ProgramParser.parseLines(Arrays.asList("OPEN /a.txt read as \"\""));
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnEmptyPathInOpen(){
		ProgramParser.parseLines(Arrays.asList("OPEN \"\" read as f"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void throwsOnEmptyHandleInClose(){
		ProgramParser.parseLines(Arrays.asList("CLOSE \"\""));
	}
}