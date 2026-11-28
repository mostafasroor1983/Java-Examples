package module12.p10_practice;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Exercise 1 (fan-out, per-call timeouts, partial results) - best FX quote across liquidity providers. Reference solution.
 *
 * <p>All providers are asked in parallel. Each call has its own timeout: a slow or failing provider is simply left out
 * ({@code completeOnTimeout(null)} / {@code exceptionally(null)}), so one bad provider never fails the whole quote.
 * The customer gets the best rate (the highest amount of target currency per unit). If NO provider answers in time,
 * the aggregate fails with a clear exception so the app can show "pricing unavailable".
 */
public final class Exercise1QuoteAggregator {
    private Exercise1QuoteAggregator() {
    }

    public record Quote(String provider, BigDecimal rate) { }

    public static final class NoQuoteException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public NoQuoteException() {
            super("no provider returned a quote in time");
        }
    }

    public static CompletableFuture<Quote> bestQuote(Map<String, Function<String, CompletableFuture<BigDecimal>>> providers,
                                                     String pair, Duration perProviderTimeout) {
        Objects.requireNonNull(pair);
        List<CompletableFuture<Optional<Quote>>> calls = providers.entrySet().stream()
                .map(e -> e.getValue().apply(pair)
                        .thenApply(rate -> Optional.of(new Quote(e.getKey(), rate)))
                        .completeOnTimeout(Optional.empty(), perProviderTimeout.toMillis(), TimeUnit.MILLISECONDS)
                        .exceptionally(t -> Optional.empty())) // recover per branch BEFORE fan-in
                .toList();
        return CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new))
                .thenApply(v -> calls.stream().map(CompletableFuture::join).flatMap(Optional::stream)
                        .max(Comparator.comparing(Quote::rate).thenComparing(Quote::provider, Comparator.reverseOrder()))
                        .orElseThrow(NoQuoteException::new));
    }
}
