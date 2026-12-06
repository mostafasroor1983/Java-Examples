package module04.p12_practice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Exercise1DailySpendTrackerV3Test {
    private static final LocalDate TODAY = LocalDate.of(2024, 3, 1);

    @Test
    void exercise1_limitAndReleaseSingleThreaded() {
        var t = new Exercise1DailySpendTrackerV3(new BigDecimal("500"));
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
        var t = new Exercise1DailySpendTrackerV3(new BigDecimal("1000"));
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

}
