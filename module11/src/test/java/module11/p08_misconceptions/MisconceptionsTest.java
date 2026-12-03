package module11.p08_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    private static final Runnable FAILS = () -> {
        throw new IllegalStateException("validation failed");
    };

    @Test
    void m01_bad_exceptionLeavesLockHeld() throws Exception {
        ReentrantLock lock = new ReentrantLock();
        assertThrows(IllegalStateException.class, () -> M01UnlockWithoutFinally.badDebit(lock, FAILS));
        boolean otherThreadGotIt = CompletableFuture.supplyAsync(lock::tryLock).get(5, TimeUnit.SECONDS);
        assertFalse(otherThreadGotIt);
    }

    @Test
    void m01_good_finallyReleases() throws Exception {
        ReentrantLock lock = new ReentrantLock();
        assertThrows(IllegalStateException.class, () -> M01UnlockWithoutFinally.goodDebit(lock, FAILS));
        assertFalse(lock.isLocked());
    }

    @Test
    void m02_bad_upgradeIsNeverGranted() {
        var cache = new M02ReadWriteUpgrade.RateCache();
        assertNull(cache.badGet("EURUSD", p -> "1.0850"));
    }

    @Test
    void m02_good_releaseThenWriteThenRecheck() {
        var cache = new M02ReadWriteUpgrade.RateCache();
        assertEquals("1.0850", cache.goodGet("EURUSD", p -> "1.0850"));
        assertEquals("1.0850", cache.goodGet("EURUSD", p -> "should not load again"));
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
    void m03_bad_oppositeTransfersDeadlock() throws Exception {
        var a = new M03LockOrdering.Account("A", 1_000);
        var b = new M03LockOrdering.Account("B", 1_000);
        var bothHoldFirst = new CyclicBarrier(2);
        var bothTriedSecond = new CyclicBarrier(2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var t1 = pool.submit(() -> M03LockOrdering.badTransfer(a, b, 100, meet(bothHoldFirst), meet(bothTriedSecond)));
            var t2 = pool.submit(() -> M03LockOrdering.badTransfer(b, a, 50, meet(bothHoldFirst), meet(bothTriedSecond)));
            assertFalse(t1.get(5, TimeUnit.SECONDS), "each holds one lock and waits for the other");
            assertFalse(t2.get(5, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void m03_good_globalOrderNeverDeadlocks() throws Exception {
        var a = new M03LockOrdering.Account("A", 1_000_000);
        var b = new M03LockOrdering.Account("B", 1_000_000);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            var f1 = pool.submit(() -> {
                start.await();
                for (int i = 0; i < 10_000; i++) {
                    M03LockOrdering.goodTransfer(a, b, 1);
                }
                return null;
            });
            var f2 = pool.submit(() -> {
                start.await();
                for (int i = 0; i < 10_000; i++) {
                    M03LockOrdering.goodTransfer(b, a, 1);
                }
                return null;
            });
            start.countDown();
            f1.get(10, TimeUnit.SECONDS);
            f2.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(2_000_000, a.balance() + b.balance());
    }

    @Test
    void m04_bad_singleThreadPoolStarves() {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            var e = assertThrows(ExecutionException.class, () -> M04NestedSubmitStarvation.badSettle(pool));
            assertInstanceOf(TimeoutException.class, e.getCause());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void m04_good_separatePool() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        ExecutorService fx = Executors.newSingleThreadExecutor();
        try {
            assertEquals("settled at 1.0850", M04NestedSubmitStarvation.goodSettle(pool, fx));
        } finally {
            pool.shutdownNow();
            fx.shutdownNow();
        }
    }

    private static void submitBlocked(ThreadPoolExecutor pool, int n, CountDownLatch release) {
        for (int i = 0; i < n; i++) {
            pool.execute(() -> {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
    }

    @Test
    void m05_bad_unboundedQueueNeverGrowsBeyondCore() {
        ThreadPoolExecutor pool = M05PoolGrowth.badPool();
        CountDownLatch release = new CountDownLatch(1);
        try {
            submitBlocked(pool, 6, release);
            assertEquals(2, pool.getPoolSize());
            assertEquals(4, pool.getQueue().size());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void m05_good_boundedQueueLetsThePoolGrow() {
        ThreadPoolExecutor pool = M05PoolGrowth.goodPool();
        CountDownLatch release = new CountDownLatch(1);
        try {
            submitBlocked(pool, 6, release);
            assertEquals(4, pool.getPoolSize(), "2 core + 2 extra once the queue (2) was full");
            assertEquals(2, pool.getQueue().size());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }
}
