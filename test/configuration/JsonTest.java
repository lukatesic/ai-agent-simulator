package configuration;

import org.junit.Test;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

public class JsonTest{

	@Test
	public void parsesSimpleObject(){
		Object result = Json.parse("{\"a\": 1, \"b\": \"tekst\"}");
		assertTrue(result instanceof Map);
		Map<?, ?> map = (Map<?, ?>) result;
		assertEquals(1L, map.get("a"));
		assertEquals("tekst", map.get("b"));
	}

	@Test
	public void parsesNestedObjectsAndArrays(){
		Object result = Json.parse("{\"vfs\": {\"mounts\": [{\"mode\": \"ro\"}, {\"mode\": \"rw\"}]}}");
		Map<?, ?> root = (Map<?, ?>) result;
		Map<?, ?> vfs = (Map<?, ?>) root.get("vfs");
		List<?> mounts = (List<?>) vfs.get("mounts");
		assertEquals(2, mounts.size());
		assertEquals("ro", ((Map<?,?>) mounts.get(0)).get("mode"));
		assertEquals("rw", ((Map<?,?>) mounts.get(1)).get("mode"));
	}

	@Test
	public void parsesEscapeSequenceInString(){
		Object result = Json.parse("{\"data\": \"prva linija\\ndruga\\ttab\\\"navodnik\\\"\"}");
		Map<?, ?> map = (Map<?, ?>) result;
		assertEquals("prva linija\ndruga\ttab\"navodnik\"", map.get("data"));
	}

	@Test
	public void parsesIntegerAndDecimalNumbers(){
		Object result = Json.parse("{\"i\": 42, \"neg\": -7, \"f\": 3.5}");
		Map<?, ?> map = (Map<?, ?>) result;
		assertEquals(42L, map.get("i"));
		assertEquals(-7L, map.get("neg"));
		assertEquals(3.5, (double)map.get("f"), 1e-9);
	}

	@Test
	public void parsesBooleanAndNull(){
		Object result = Json.parse("{\"a\": true, \"b\": false, \"c\": null}");
		Map<?, ?> map = (Map<?,?>) result;
		assertEquals(Boolean.TRUE, map.get("a"));
		assertEquals(Boolean.FALSE, map.get("b"));
		assertTrue(map.containsKey("c"));
		assertNull(map.get("c"));
	}

	@Test
	public void parsesEmptyObjectAndArray(){
		Map<?,?> obj = (Map<?,?>) Json.parse("{}");
		assertTrue(obj.isEmpty());
		List<?> array = (List<?>) Json.parse("[]");
		assertTrue(array.isEmpty());
	}

	@Test(expected = Json.JsonParserException.class)
	public void throwsOnExtraContentAfterValue(){
		Json.parse("{\"a\": 1} visak");
	}
}