package configuration;

import model.Operation;
import model.OpenMode;
import model.OperationType;
import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import static org.junit.Assert.*;

public class RandomProgramGeneratorTest{

    private static final List<String> ALL = Arrays.asList("/shared/r.txt", "/work/a.txt", "/work/b.txt");
    private static final List<String> WRITABLE = Arrays.asList("/work/a.txt", "/work/b.txt");

    private List<Operation> generate(long seed, int count){
        return RandomProgramGenerator.generate(new Random(seed), ALL, WRITABLE, count);
    }

    private String describe(List<Operation> ops){
        StringBuilder sb = new StringBuilder();
        for(Operation o : ops)
            sb.append(o).append('\n');
        return sb.toString();
    }

    @Test
    public void sameSeedGivesSameProgram(){
        assertEquals(describe(generate(42L, 12)), describe(generate(42L, 12)));
    }

    @Test
    public void differentSeedsGiveDifferentPrograms(){
        boolean foundDifference = false;
        for(int s = 1; s <= 20 && !foundDifference; s++){
            if(!describe(generate(1L, 12)).equals(describe(generate(1L + s, 12))))
                foundDifference = true;
        }
        assertTrue("generator uvijek daje isti program bez obzira na sjeme", foundDifference);
    }

    @Test
    public void generatesAtLeastRequestedOperationCount(){
        for(int count = 1; count <= 20; count++){
            List<Operation> ops = generate(count, count);
            assertTrue("trazeno " + count + ", dobijeno " + ops.size(), ops.size() >= count);
        }
    }

    @Test
    public void neverOpensNonWritablePathInExclusiveMode(){
        for(long seed = 1; seed <= 200; seed++){
            for(Operation o : generate(seed, 15)){
                if(o.type == OperationType.OPEN && o.mode.isExclusive()){
                    assertTrue("sjeme " + seed + ": ekskluzivno otvaranje neupisive putanje " + o.path,
                            WRITABLE.contains(o.path));
                }
            }
        }
    }

    @Test
    public void generatesOnlyReadsWhenNoWritablePaths(){
        List<Operation> ops = RandomProgramGenerator.generate(new Random(7), ALL, Collections.<String>emptyList(), 20);
        for(Operation o : ops){
            assertTrue("generisana operacija izmjene bez ijedne upisive putanje: " + o,
                    o.type != OperationType.WRITE && o.type != OperationType.APPEND);
            if(o.type == OperationType.OPEN)
                assertEquals(OpenMode.READ, o.mode);
        }
    }

    @Test
    public void agentNeverHasTwoOpenHandlesOnSamePath(){
        for(long seed = 1; seed <= 200; seed++){
            Map<String, String> opened = new LinkedHashMap<>();
            for(Operation o : generate(seed, 15)){
                if(o.type == OperationType.OPEN){
                    assertFalse("sjeme " + seed + ": putanja " + o.path + " se otvara dva puta istovremeno",
                            opened.containsValue(o.path));
                    opened.put(o.fileHandle, o.path);
                }else if(o.type == OperationType.CLOSE){
                    opened.remove(o.fileHandle);
                }
            }
        }
    }

    @Test
    public void everyOpenHandleIsClosedAtEnd(){
        for(long seed = 1; seed <= 200; seed++){
            List<String> opened = new ArrayList<>();
            for(Operation o : generate(seed, 15)){
                if(o.type == OperationType.OPEN)
                    opened.add(o.fileHandle);
                else if(o.type == OperationType.CLOSE)
                    opened.remove(o.fileHandle);
            }
            assertTrue("sjeme " + seed + ": ostali nezatvoreni handle-ovi " + opened, opened.isEmpty());
        }
    }

    @Test
    public void operationsExecuteOnlyOnOpenHandle(){
        for(long seed = 1; seed <= 200; seed++){
            Map<String, OpenMode> opened = new LinkedHashMap<>();
            for(Operation o : generate(seed, 15)){
                switch(o.type){
                    case OPEN:
                        opened.put(o.fileHandle, o.mode);
                        break;
                    case CLOSE:
                        assertTrue("CLOSE nepoznatog handle-a, sjeme " + seed, opened.containsKey(o.fileHandle));
                        opened.remove(o.fileHandle);
                        break;
                    case THINK:
                        break;
                    default:
                        assertTrue("operacija nad nepoznatim handle-om, sjeme " + seed, opened.containsKey(o.fileHandle));
                        if(o.type == OperationType.WRITE || o.type == OperationType.APPEND){
                            assertTrue("izmjena preko handle-a otvorenog za citanje, sjeme " + seed,
                                    opened.get(o.fileHandle).isExclusive());
                        }
                        break;
                }
            }
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void throwsWithoutAnyPath(){
        RandomProgramGenerator.generate(new Random(1), Collections.<String>emptyList(), Collections.<String>emptyList(), 5);
    }
}