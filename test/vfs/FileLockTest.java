package vfs;

import model.Agent;
import model.OpenMode;
import model.Operation;
import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.*;

public class FileLockTest{
	private Agent agent(String name){
		return new Agent(name, 0, 1, Collections.<Operation>emptyList());
	}

	@Test
	public void emptyLockImmediatelyGrantsAnyRequest(){
		FileLock lock = new FileLock();
		Agent a = agent("A");
		assertTrue(lock.canGrantImmediately(a, OpenMode.READ));
		assertTrue(lock.canGrantImmediately(a, OpenMode.WRITE));
		assertTrue(lock.canGrantImmediately(a, OpenMode.APPEND));
	}

	@Test
	public void multipleReadersCanHoldLockSimultaneously(){
		FileLock lock = new FileLock();
		Agent r1 = agent("R1");
		Agent r2 = agent("R2");
		Agent w1 = agent("W1");
		assertTrue(lock.canGrantImmediately(r1, OpenMode.READ));
		lock.grant(r1, OpenMode.READ);
		assertTrue(lock.canGrantImmediately(r2, OpenMode.READ));
		lock.grant(r2, OpenMode.READ);
		assertFalse(lock.canGrantImmediately(w1, OpenMode.WRITE));
		assertEquals(2, lock.currentHolders(OpenMode.WRITE).size());
	}

	@Test
	public void writerRequiresCompletelyFreeFile(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent other = agent("D");
		lock.grant(w1, OpenMode.WRITE);
		assertFalse(lock.canGrantImmediately(other, OpenMode.READ));
		assertFalse(lock.canGrantImmediately(other, OpenMode.WRITE));
		assertEquals(Collections.singletonList(w1), lock.currentHolders(OpenMode.READ));
	}

	@Test
	public void releaseGrantsToNextWriterInQueue(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent w2 = agent("W2");
		Agent other = agent("D");
		lock.grant(w1, OpenMode.WRITE);
		assertFalse(lock.canGrantImmediately(w2, OpenMode.WRITE));
		lock.enqueue(w2, OpenMode.WRITE);
		List<FileLock.Waiter> granted = lock.release(w1);
		assertEquals(1, granted.size());
		assertEquals(w2, granted.get(0).agent);
		assertEquals(OpenMode.WRITE, granted.get(0).mode);
		assertFalse(lock.canGrantImmediately(other, OpenMode.READ));
	}

	@Test
	public void releaseGrantsMultipleConsecutiveReadersFromQueueAtOnce(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent w2 = agent("W2");
		Agent r1 = agent("R1");
		Agent r2 = agent("R2");
		lock.grant(w1, OpenMode.WRITE);
		lock.enqueue(r1, OpenMode.READ);
		lock.enqueue(r2, OpenMode.READ);
		lock.enqueue(w2, OpenMode.WRITE);
		List<FileLock.Waiter> granted = lock.release(w1);
		assertEquals(2, granted.size());
		assertEquals(r1, granted.get(0).agent);
		assertEquals(r2, granted.get(1).agent);
		assertFalse(lock.canGrantImmediately(w2, OpenMode.WRITE));
	}

	@Test
	public void strictFifoPreventsQueueJumping(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent r1 = agent("R1");
		Agent r2 = agent("R2");
		lock.grant(r1, OpenMode.READ);
		assertFalse(lock.canGrantImmediately(w1, OpenMode.WRITE));
		lock.enqueue(w1, OpenMode.WRITE);
		assertFalse("novi citalac ne smije preskociti pisca koji vec ceka", lock.canGrantImmediately(r2, OpenMode.READ));
	}

	@Test
	public void readerBehindQueuedWriterWaitsForThatWriter(){
		FileLock lock = new FileLock();
		Agent r1 = agent("R1");
		Agent w1 = agent("W1");
		Agent r2 = agent("R2");
		lock.grant(r1, OpenMode.READ);
		lock.enqueue(w1, OpenMode.WRITE);
		assertFalse(lock.canGrantImmediately(r2, OpenMode.READ));
		assertTrue("citaoci nisu nosioci za READ zahtjev", lock.currentHolders(OpenMode.READ).isEmpty());
		assertEquals("novi citalac staje iza W1 pa mora zavisiti od njega", Collections.singletonList(w1), lock.wouldWaitFor(OpenMode.READ));
	}

	@Test
	public void waiterDependenciesIncludeHolderAndQueuePredecessors(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent w2 = agent("W2");
		Agent w3 = agent("W3");
		lock.grant(w1, OpenMode.WRITE);
		lock.enqueue(w2, OpenMode.WRITE);
		lock.enqueue(w3, OpenMode.WRITE);
		Map<Agent, List<Agent>> dependencies = lock.waiterDependencies();
		assertEquals(2, dependencies.size());
		assertEquals(Collections.singletonList(w1), dependencies.get(w2));
		assertEquals(Arrays.asList(w1, w2), dependencies.get(w3));
	}

	@Test
	public void dependenciesPointToNewHolderAfterRelease(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent w2 = agent("W2");
		Agent w3 = agent("W3");
		lock.grant(w1, OpenMode.WRITE);
		lock.enqueue(w2, OpenMode.WRITE);
		lock.enqueue(w3, OpenMode.WRITE);
		lock.release(w1);
		Map<Agent, List<Agent>> dependencies = lock.waiterDependencies();
		assertEquals(1, dependencies.size());
		assertEquals("W3 sada ceka na W2, a ne vise na W1", Collections.singletonList(w2), dependencies.get(w3));
	}

	@Test
	public void releasingUnknownAgentDoesNothing(){
		FileLock lock = new FileLock();
		Agent w1 = agent("W1");
		Agent other = agent("D");
		lock.grant(w1, OpenMode.WRITE);
		List<FileLock.Waiter> granted = lock.release(agent("Nepoznat"));
		assertTrue(granted.isEmpty());
		assertFalse(lock.canGrantImmediately(other, OpenMode.READ));
	}

	@Test
	public void lockIsCountedByOpenHandlesOfSameAgent(){
		FileLock lock = new FileLock();
		Agent reader = agent("C");
		Agent writer = agent("P");
		lock.grant(reader, OpenMode.READ);
		lock.grant(reader, OpenMode.READ);
		lock.release(reader);
		assertTrue("agent jos uvijek drzi jedan handle", lock.holdsLock(reader));
		assertFalse("pisac ne smije dobiti bravu dok je drzi jos jedan handle", lock.canGrantImmediately(writer, OpenMode.WRITE));
		lock.release(reader);
		assertFalse(lock.holdsLock(reader));
		assertTrue(lock.canGrantImmediately(writer, OpenMode.WRITE));
	}

	@Test
	public void sameAgentCanLockAgainWithoutWaitingForItself(){
		FileLock lock = new FileLock();
		Agent a = agent("A");
		lock.grant(a, OpenMode.WRITE);
		assertTrue("agent koji vec drzi bravu ne smije cekati sam sebe", lock.canGrantImmediately(a, OpenMode.READ));
		assertTrue(lock.canGrantImmediately(a, OpenMode.WRITE));
	}

	@Test
	public void upgradeIsPossibleOnlyIfAgentIsSoleHolder(){
		FileLock lock = new FileLock();
		Agent r1 = agent("R1");
		Agent r2 = agent("R2");
		lock.grant(r1, OpenMode.READ);
		assertTrue("jedini citalac smije nadograditi bravu", lock.canGrantImmediately(r1, OpenMode.WRITE));
		lock.grant(r2, OpenMode.READ);
		assertFalse("nadogradnja nije moguca dok i drugi drze bravu", lock.canGrantImmediately(r1, OpenMode.WRITE));
		assertTrue("ali agent i dalje drzi bravu, pa to nije ciklus nego greska", lock.holdsLock(r1));
	}

	@Test
	public void repeatedHolderRequestDoesNotQueueBehindWaiters(){
		FileLock lock = new FileLock();
		Agent r1 = agent("R1");
		Agent w1 = agent("W1");
		lock.grant(r1, OpenMode.READ);
		lock.enqueue(w1, OpenMode.WRITE);
		assertTrue("inace bi agent cekao iza pisca koji ceka na njega samog", lock.canGrantImmediately(r1, OpenMode.READ));
	}
}