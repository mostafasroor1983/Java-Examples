package module10.p09_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    private static void inParallel(Runnable a, Runnable b) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            CompletableFuture.allOf(CompletableFuture.runAsync(a, pool), CompletableFuture.runAsync(b, pool))
                    .get(5, TimeUnit.SECONDS);
        }
    }

    private static Runnable meet(CyclicBarrier barrier) {
        return () -> {
            try {
                barrier.await(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        };
    }

    @Test
    void m01_bad_casOnBoxedLongFailsForEqualValue() {
        AtomicReference<Long> version = new AtomicReference<>(1000L);
        assertFalse(M01CasComparesValues.badBumpVersion(version, 1000L));
        assertEquals(1000L, version.get());
    }

    @Test
    void m01_good_primitiveCas() {
        AtomicLong version = new AtomicLong(1000L);
        assertTrue(M01CasComparesValues.goodBumpVersion(version, 1000L));
        assertEquals(1001L, version.get());
    }

    @Test
    void m02_bad_getThenSetLosesADeposit() throws Exception {
        AtomicLong balance = new AtomicLong();
        var barrier = new CyclicBarrier(2);
        inParallel(() -> M02GetThenSet.badDeposit(balance, 100, meet(barrier)),
                () -> M02GetThenSet.badDeposit(balance, 50, meet(barrier)));
        assertNotEquals(150, balance.get());
    }

    @Test
    void m02_good_singleAtomicCall() throws Exception {
        AtomicLong balance = new AtomicLong();
        var barrier = new CyclicBarrier(2);
        inParallel(() -> M02GetThenSet.goodDeposit(balance, 100, meet(barrier)),
                () -> M02GetThenSet.goodDeposit(balance, 50, meet(barrier)));
        assertEquals(150, balance.get());
    }

    @Test
    void m03_bad_readerSeesMoneyMissing() {
        var book = new M03TwoAtomicsAreNotOne.BadBook();
        long[] seen = new long[1];
        book.transfer(100, () -> seen[0] = book.total());
        assertEquals(1_900, seen[0]);
        assertEquals(2_000, book.total());
    }

    @Test
    void m03_good_readerSeesAWholeState() {
        var book = new M03TwoAtomicsAreNotOne.GoodBook();
        long[] seen = new long[1];
        book.transfer(100, () -> seen[0] = book.total());
        assertEquals(2_000, seen[0]);
        assertEquals(2_000, book.total());
    }

    @Test
    void m04_bad_sideEffectRepeatedOnRetry() {
        AtomicLong balance = new AtomicLong(1_000);
        AtomicInteger sms = new AtomicInteger();
        M04SideEffectsInUpdate.badWithdraw(balance, 100, sms, () -> balance.addAndGet(-10));
        assertEquals(890, balance.get());
        assertEquals(2, sms.get(), "one withdrawal, two SMS");
    }

    @Test
    void m04_good_sideEffectOnce() {
        AtomicLong balance = new AtomicLong(1_000);
        AtomicInteger sms = new AtomicInteger();
        M04SideEffectsInUpdate.goodWithdraw(balance, 100, sms, () -> balance.addAndGet(-10));
        assertEquals(890, balance.get());
        assertEquals(1, sms.get());
    }

    @Test
    void m05_bad_abaResurrectsAPoppedNode() {
        var b = new M05AbaProblem.Node("job-B", null);
        var a = new M05AbaProblem.Node("job-A", b);
        var stack = new M05AbaProblem.BadStack();
        stack.push(a);
        String popped = stack.pop(() -> {
            // "another thread": pops A, pops B, pushes A again (same node object)
            stack.push(b);
            stack.push(null);
            stack.push(a);
        });
        assertEquals("job-A", popped);
        assertSame(b, stack.top.get(), "B was already taken, but it is back on top");
    }

    @Test
    void m05_good_stampDetectsTheChange() {
        var b = new M05AbaProblem.Node("job-B", null);
        var a = new M05AbaProblem.Node("job-A", b);
        var stack = new M05AbaProblem.GoodStack();
        stack.set(a);
        String popped = stack.pop(() -> {
            stack.set(b);
            stack.set(null);
            stack.set(a);
        });
        assertNull(popped, "CAS fails: same reference, different stamp");
        assertSame(a, stack.top.getReference());
    }
}
