package module10.p06_snapshot;

import module10.p06_snapshot.QuoteBook.Quote;
import module10.p06_snapshot.QuoteBook.Snapshot;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Thread-safety proofs for {@link QuoteBook}: see the "Thread safety" note on the class. */
class QuoteBookThreadSafetyTest {

    @Test
    void good_concurrentPublishersNeverLoseAnUpdate() throws Exception {
        QuoteBook book = new QuoteBook();

        runTogether(8, t -> {
            for (int i = 1; i <= 200; i++) {
                book.publish(Map.of("PAIR-" + t, new Quote(i, i + 1)), Instant.EPOCH);
            }
        });

        Snapshot last = book.snapshot();
        assertEquals(1_600, last.version(), "8 x 200 publishes, every one counted");
        for (int t = 0; t < 8; t++) {
            assertEquals(200, last.quotes().get("PAIR-" + t).bidMicros(), "each pair kept its latest quote");
        }
    }

    @Test
    void good_readersAlwaysSeeAMatchingSetOfPrices() throws Exception {
        QuoteBook book = new QuoteBook();
        AtomicBoolean writerDone = new AtomicBoolean();
        AtomicInteger mismatches = new AtomicInteger();

        runTogether(2, t -> {
            if (t == 0) {                                 // writer: both pairs always get the same bid
                for (int i = 1; i <= 20_000; i++) {
                    book.publish(Map.of("EURUSD", new Quote(i, i + 1), "GBPUSD", new Quote(i, i + 1)), Instant.EPOCH);
                }
                writerDone.set(true);
            } else {                                      // reader: one snapshot = one moment in time
                while (!writerDone.get()) {
                    Snapshot s = book.snapshot();
                    Quote eur = s.quotes().get("EURUSD");
                    Quote gbp = s.quotes().get("GBPUSD");
                    if (eur != null && eur.bidMicros() != gbp.bidMicros()) {
                        mismatches.incrementAndGet();
                    }
                }
            }
        });

        assertEquals(0, mismatches.get());
    }

    @Test
    void bad_tornQuoteLetsAReaderSeeANewBidWithAnOldAsk() throws Exception {
        TornQuote quote = new TornQuote();
        AtomicBoolean stop = new AtomicBoolean();
        AtomicBoolean sawTorn = new AtomicBoolean();

        runTogether(2, t -> {
            if (t == 0) {                                 // writer: bid and ask are always equal
                for (long i = 1; !stop.get(); i++) {
                    quote.update(i, i);
                }
            } else {                                      // reader: look for bid != ask, for up to 5 s
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
                while (!sawTorn.get() && System.nanoTime() < deadline) {
                    long[] read = quote.read();
                    if (read[0] != read[1]) {
                        sawTorn.set(true);
                    }
                }
                stop.set(true);
            }
        });

        assertTrue(sawTorn.get(), "two volatile fields are not one atomic pair");
    }

    // ---- helpers ---------------------------------------------------------------------------------------------

    interface Task {
        void run(int thread) throws Exception;
    }

    /** Starts {@code threads} threads that all begin at the same moment, then waits for all of them (max 10 s). */
    private static void runTogether(int threads, Task task) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        List<Thread> started = new ArrayList<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        for (int i = 0; i < threads; i++) {
            int id = i;
            Thread t = new Thread(() -> {
                try {
                    start.await();
                    task.run(id);
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            });
            started.add(t);
            t.start();
        }
        start.countDown();
        for (Thread t : started) {
            t.join(10_000);
            assertFalse(t.isAlive(), "a thread is stuck (deadlock?)");
        }
        if (failure.get() != null) {
            fail(failure.get());
        }
    }

    /** Waits until {@code t} is parked: blocked on a lock, or waiting for a signal. */
    private static void awaitParked(Thread t) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (t.getState() != Thread.State.BLOCKED && t.getState() != Thread.State.WAITING
                && t.getState() != Thread.State.TIMED_WAITING) {
            assertTrue(System.nanoTime() < deadline, "thread never started waiting: " + t.getState());
            Thread.sleep(1);
        }
    }
}
