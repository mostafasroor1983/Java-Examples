package module04.p10_practice;

import module04.p10_practice.Exercise2PaymentWorkQueue.Priority;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module04 practice exercises. */
class PracticeTest {
    private static final LocalDate TODAY = LocalDate.of(2024, 3, 1);

    @Test
    void exercise1_limitAndReleaseSingleThreaded() {
        var t = new Exercise1DailySpendTracker(new BigDecimal("500"));
        assertTrue(t.tryAuthorise("card-1", TODAY, new BigDecimal("300")));
        assertFalse(t.tryAuthorise("card-1", TODAY, new BigDecimal("200.01")), "would exceed");
        assertEquals(new BigDecimal("300"), t.spentOn("card-1", TODAY), "rejected attempt not recorded");
        assertTrue(t.tryAuthorise("card-1", TODAY.plusDays(1), new BigDecimal("500")), "new day, new limit");
        t.release("card-1", TODAY, new BigDecimal("300"));
        assertEquals(BigDecimal.ZERO, t.spentOn("card-1", TODAY));
        assertFalse(t.tryAuthorise("card-2", TODAY, new BigDecimal("600")));
        assertEquals(BigDecimal.ZERO, t.spentOn("card-2", TODAY), "rejected first attempt leaves no entry");
        assertEquals(0, t.purgeBefore(TODAY));
        assertEquals(1, t.purgeBefore(TODAY.plusDays(2)));
    }

    @Test
    void exercise1_neverOverspendsUnderContention() throws Exception {
        var t = new Exercise1DailySpendTracker(new BigDecimal("1000"));
        AtomicInteger approved = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 16; i++) {
            pool.submit(() -> {
                start.await();
                for (int j = 0; j < 500; j++) if (t.tryAuthorise("card-1", TODAY, BigDecimal.ONE)) approved.incrementAndGet();
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS));
        assertEquals(1000, approved.get(), "exactly the limit, never more");
        assertEquals(new BigDecimal("1000"), t.spentOn("card-1", TODAY));
    }

    @Test
    void exercise2_priorityThenFifo() {
        var q = new Exercise2PaymentWorkQueue(100);
        q.submit("n1", Priority.NORMAL);
        q.submit("b1", Priority.BULK);
        q.submit("u1", Priority.URGENT);
        q.submit("n2", Priority.NORMAL);
        q.submit("u2", Priority.URGENT);
        assertEquals(List.of("u1", "u2", "n1", "n2", "b1"),
                q.drainAll().stream().map(Exercise2PaymentWorkQueue.Task::paymentId).toList());
    }

    @Test
    void exercise2_backPressureAndConcurrentConsumers() throws Exception {
        var small = new Exercise2PaymentWorkQueue(2);
        assertTrue(small.submit("a", Priority.NORMAL));
        assertTrue(small.submit("b", Priority.NORMAL));
        assertFalse(small.submit("c", Priority.URGENT), "full");

        var q = new Exercise2PaymentWorkQueue(10_000);
        for (int i = 0; i < 5_000; i++) q.submit("p" + i, i % 3 == 0 ? Priority.URGENT : Priority.NORMAL);
        Set<String> processed = ConcurrentHashMap.newKeySet();
        ExecutorService consumers = Executors.newFixedThreadPool(4);
        for (int c = 0; c < 4; c++) {
            consumers.submit(() -> {
                Exercise2PaymentWorkQueue.Task task;
                while ((task = q.next(50, TimeUnit.MILLISECONDS)) != null) assertTrue(processed.add(task.paymentId()), "no duplicates");
                return null;
            });
        }
        consumers.shutdown();
        assertTrue(consumers.awaitTermination(20, TimeUnit.SECONDS));
        assertEquals(5_000, processed.size(), "every payment processed exactly once");
        assertNull(q.next(1, TimeUnit.MILLISECONDS));
    }
}
