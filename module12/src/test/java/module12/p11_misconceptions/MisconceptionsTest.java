package module12.p11_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    private static ExecutorService named(String name) {
        return Executors.newFixedThreadPool(2, r -> new Thread(r, name));
    }

    @Test
    void m01_bad_completedFutureRunsStageOnTheCaller() {
        String ran = M01ThenApplyIsNotAsync.badCheck(CompletableFuture.completedFuture("q")).join();
        assertEquals(Thread.currentThread().getName(), ran);
    }

    @Test
    void m01_good_asyncWithOwnExecutor() {
        try (ExecutorService fraud = named("fraud")) {
            assertEquals("fraud", M01ThenApplyIsNotAsync.goodCheck(CompletableFuture.completedFuture("q"), fraud).join());
        }
    }

    @Test
    void m02_bad_wrapperHidesTheTimeout() {
        assertEquals("UNKNOWN", M02WrappedExceptions.badClassify().join());
    }

    @Test
    void m02_good_unwrappedCauseIsClassified() {
        assertEquals("RETRY", M02WrappedExceptions.goodClassify().join());
    }

    private static Runnable interruptibleWork(CountDownLatch started, AtomicBoolean interrupted, CountDownLatch finished) {
        return () -> {
            started.countDown();
            try {
                Thread.sleep(400);
            } catch (InterruptedException e) {
                interrupted.set(true);
            } finally {
                finished.countDown();
            }
        };
    }

    @Test
    void m03_bad_cancelDoesNotStopTheWork() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            var started = new CountDownLatch(1);
            var finished = new CountDownLatch(1);
            var interrupted = new AtomicBoolean();
            var f = M03CancelDoesNotInterrupt.badStart(interruptibleWork(started, interrupted, finished), pool);
            started.await(5, TimeUnit.SECONDS);
            assertTrue(f.cancel(true));
            assertThrows(CancellationException.class, f::join);
            assertTrue(finished.await(5, TimeUnit.SECONDS));
            assertFalse(interrupted.get(), "the task ran to the end");
        }
    }

    @Test
    void m03_good_executorFutureInterrupts() throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            var started = new CountDownLatch(1);
            var finished = new CountDownLatch(1);
            var interrupted = new AtomicBoolean();
            var f = M03CancelDoesNotInterrupt.goodStart(interruptibleWork(started, interrupted, finished), pool);
            started.await(5, TimeUnit.SECONDS);
            f.cancel(true);
            assertTrue(finished.await(5, TimeUnit.SECONDS));
            assertTrue(interrupted.get());
        }
    }

    @Test
    void m04_bad_allOfWaitsForTheSlowOne() {
        var slow = new CompletableFuture<String>();
        var failed = CompletableFuture.<String>failedFuture(new IllegalStateException("sanctions hit"));
        var all = M04AllOfWaitsForAll.badAll(List.of(failed, slow));
        assertFalse(all.isDone(), "already rejected, but still waiting");
        slow.complete("ok");
        assertTrue(all.isCompletedExceptionally());
    }

    @Test
    void m04_good_failFast() {
        var slow = new CompletableFuture<String>();
        var failed = CompletableFuture.<String>failedFuture(new IllegalStateException("sanctions hit"));
        var all = M04AllOfWaitsForAll.goodAll(List.of(failed, slow));
        assertTrue(all.isCompletedExceptionally());
        var ok = M04AllOfWaitsForAll.goodAll(List.of(CompletableFuture.completedFuture(1), CompletableFuture.completedFuture(2)));
        assertTrue(ok.isDone() && !ok.isCompletedExceptionally());
    }

    @Test
    void m05_bad_defaultIsTheSharedPool_good_isYourOwn() {
        String bad = M05CommonPoolForBlocking.badLookup().join();
        assertFalse(bad.startsWith("io"), "runs on a JVM-wide thread: " + bad);
        try (ExecutorService io = named("io-pool")) {
            assertEquals("io-pool", M05CommonPoolForBlocking.goodLookup(io).join());
        }
    }

    @Test
    void m06_bad_outerFutureCompletesBeforeTheCharge() {
        var charge = new CompletableFuture<String>();
        var result = M06ThenApplyVsThenCompose.badPay(CompletableFuture.completedFuture("acc-1"), a -> charge);
        assertTrue(result.isDone(), "looks finished");
        assertFalse(result.join().isDone(), "but the charge is still running");
    }

    @Test
    void m06_good_composeWaitsForTheInnerFuture() {
        var charge = new CompletableFuture<String>();
        var result = M06ThenApplyVsThenCompose.goodPay(CompletableFuture.completedFuture("acc-1"), a -> charge);
        assertFalse(result.isDone());
        charge.complete("charged");
        assertEquals("charged", result.join());
    }
}
