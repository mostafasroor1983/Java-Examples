package module09.p09_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    private static void inParallel(Runnable a, Runnable b) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CompletableFuture.allOf(CompletableFuture.runAsync(a, pool), CompletableFuture.runAsync(b, pool))
                    .get(5, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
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
    void m01_bad_volatileCounterLosesAnUpdate() throws Exception {
        var c = new M01VolatileIsNotAtomic.BadCounter();
        var barrier = new CyclicBarrier(2);
        inParallel(() -> c.increment(meet(barrier)), () -> c.increment(meet(barrier)));
        assertEquals(1, c.get(), "two increments, one lost");
    }

    @Test
    void m01_good_atomicCounterKeepsBoth() throws Exception {
        var c = new M01VolatileIsNotAtomic.GoodCounter();
        var barrier = new CyclicBarrier(2);
        inParallel(() -> c.increment(meet(barrier)), () -> c.increment(meet(barrier)));
        assertEquals(2, c.get());
    }

    @Test
    void m02_bad_interruptFlagIsLost() {
        Thread.currentThread().interrupt();          // someone asked us to stop
        M02SwallowedInterrupt.badPause(1_000);       // sleep throws at once and clears the flag
        assertFalse(Thread.interrupted());
    }

    @Test
    void m02_good_interruptFlagIsRestored() {
        Thread.currentThread().interrupt();
        M02SwallowedInterrupt.goodPause(1_000);
        assertTrue(Thread.interrupted());            // also clears it so other tests are unaffected
    }

    @Test
    void m03_bad_runExecutesOnTheCaller() {
        assertEquals(Thread.currentThread().getName(), M03RunIsNotStart.badRunsOn());
    }

    @Test
    void m03_good_startCreatesANewThread() throws InterruptedException {
        assertEquals("worker", M03RunIsNotStart.goodRunsOn());
    }

    private static final List<Runnable> BATCH = List.of(() -> { }, () -> {
        throw new IllegalStateException("bank rejected");
    });

    @Test
    void m04_bad_submittedFailureIsNeverSeen() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        assertEquals(0, M04SubmitHidesExceptions.badRunBatch(pool, BATCH));
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
    }

    @Test
    void m04_good_futuresAreChecked() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        assertEquals(1, M04SubmitHidesExceptions.goodRunBatch(pool, BATCH));
        pool.shutdown();
    }

    @Test
    void m05_bad_shutdownReturnsWhileTaskStillRuns() throws InterruptedException {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger done = new AtomicInteger();
        pool.submit(() -> {
            release.await();
            return done.incrementAndGet();
        });
        M05ShutdownDoesNotWait.badStop(pool);
        assertEquals(0, done.get(), "shutdown returned before the task finished");
        release.countDown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
    }

    @Test
    void m05_good_awaitTerminationWaits() throws InterruptedException {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicInteger done = new AtomicInteger();
        pool.submit(() -> {
            Thread.sleep(50);
            return done.incrementAndGet();
        });
        assertTrue(M05ShutdownDoesNotWait.goodStop(pool, 5_000));
        assertEquals(1, done.get());
    }

    @Test
    void m06_bad_nextTaskSeesPreviousCustomer() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();   // one thread, reused
        AtomicReference<String> seen = new AtomicReference<>();
        pool.submit(M06ThreadLocalInPools.badTask("alice", () -> { })).get();
        pool.submit(M06ThreadLocalInPools.badTask(null, () -> seen.set(M06ThreadLocalInPools.CUSTOMER.get()))).get();
        pool.shutdown();
        assertEquals("alice", seen.get());
    }

    @Test
    void m06_good_contextClearedAfterEachTask() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        AtomicReference<String> seen = new AtomicReference<>("unset");
        pool.submit(M06ThreadLocalInPools.goodTask("alice", () -> { })).get();
        pool.submit(M06ThreadLocalInPools.goodTask(null, () -> seen.set(M06ThreadLocalInPools.CUSTOMER.get()))).get();
        pool.shutdown();
        assertNull(seen.get());
    }
}
