package module12.p10_practice;

import module12.p10_practice.Exercise1QuoteAggregator.Quote;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module12 practice exercises. */
class PracticeTest {
    private final ExecutorService pool = Executors.newFixedThreadPool(4);

    @AfterEach
    void stop() {
        pool.shutdownNow();
    }

    private CompletableFuture<BigDecimal> after(long millis, String rate) {
        return CompletableFuture.supplyAsync(() -> new BigDecimal(rate),
                CompletableFuture.delayedExecutor(millis, TimeUnit.MILLISECONDS, pool));
    }

    @Test
    void exercise1_bestOfRespondersIgnoringSlowAndFailing() throws Exception {
        Map<String, Function<String, CompletableFuture<BigDecimal>>> providers = new LinkedHashMap<>();
        providers.put("lp-a", pair -> after(10, "1.0841"));
        providers.put("lp-b", pair -> after(10, "1.0855"));
        providers.put("lp-slow", pair -> after(5_000, "1.2000"));   // best rate, but too late
        providers.put("lp-broken", pair -> CompletableFuture.failedFuture(new IllegalStateException("503")));
        Quote best = Exercise1QuoteAggregator.bestQuote(providers, "EURUSD", Duration.ofMillis(200)).get(5, TimeUnit.SECONDS);
        assertEquals(new Quote("lp-b", new BigDecimal("1.0855")), best);
    }

    @Test
    void exercise1_noResponderFailsClearly() {
        Map<String, Function<String, CompletableFuture<BigDecimal>>> providers =
                Map.of("lp-slow", pair -> after(5_000, "1.1"), "lp-broken", pair -> CompletableFuture.failedFuture(new RuntimeException()));
        var ex = assertThrows(ExecutionException.class,
                () -> Exercise1QuoteAggregator.bestQuote(providers, "EURUSD", Duration.ofMillis(50)).get(5, TimeUnit.SECONDS));
        assertInstanceOf(Exercise1QuoteAggregator.NoQuoteException.class, ex.getCause());
    }

    @Test
    void exercise2_fastPrimaryNeverHedges() throws Exception {
        AtomicInteger secondaryCalls = new AtomicInteger();
        var answer = Exercise2HedgedRequest.hedged(() -> CompletableFuture.completedFuture("balance=100"),
                () -> { secondaryCalls.incrementAndGet(); return CompletableFuture.completedFuture("balance=100"); },
                Duration.ofMillis(100), pool).get(5, TimeUnit.SECONDS);
        assertEquals("primary", answer.source());
        Thread.sleep(150); // past the hedge delay: the delayed hedge must notice the winner and not call the secondary
        assertEquals(0, secondaryCalls.get());
    }

    @Test
    void exercise2_slowPrimaryHedgedAndCancelled() throws Exception {
        CompletableFuture<String> slowPrimary = new CompletableFuture<>(); // never completes on its own
        var answer = Exercise2HedgedRequest.hedged(() -> slowPrimary, () -> CompletableFuture.completedFuture("balance=100"),
                Duration.ofMillis(30), pool).get(5, TimeUnit.SECONDS);
        assertEquals("secondary", answer.source());
        assertTrue(slowPrimary.isCancelled(), "loser cancelled");
    }

    @Test
    void exercise2_primaryFailsFastThenSecondaryAndBothFailing() throws Exception {
        var answer = Exercise2HedgedRequest.hedged(() -> CompletableFuture.<String>failedFuture(new IllegalStateException("primary down")),
                () -> CompletableFuture.completedFuture("ok"), Duration.ofSeconds(10), pool).get(5, TimeUnit.SECONDS);
        assertEquals("secondary", answer.source(), "no need to wait for the hedge delay");
        var both = Exercise2HedgedRequest.hedged(() -> CompletableFuture.<String>failedFuture(new IllegalStateException("p")),
                () -> CompletableFuture.<String>failedFuture(new IllegalStateException("s")), Duration.ofSeconds(10), pool);
        var ex = assertThrows(ExecutionException.class, () -> both.get(5, TimeUnit.SECONDS));
        assertEquals("s", ex.getCause().getMessage());
    }
}
