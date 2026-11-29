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
 * Exercise 1 (fan-out (توزيع العمل على عدة مهام بالتوازي), per-call timeouts (مهلة زمنية قصوى), partial results) - best FX quote (عرض سعر صالح لفترة محددة) across liquidity (السيولة: توفر النقد للوفاء بالالتزامات) providers. Reference solution.
 *
 * <p>All providers are asked in parallel. Each call has its own timeout: a slow or failing provider is simply left out
 * ({@code completeOnTimeout(null)} / {@code exceptionally(null)}), so one bad provider never fails the whole quote.
 * The customer gets the best rate (the highest amount of target currency per unit). If NO provider answers in time,
 * the aggregate fails with a clear exception so the app can show "pricing unavailable".
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code reversed()} flips the whole comparator chain so far; {@code reverseOrder()} gives descending natural order.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code flatMap}: map each element to a stream (or Optional) and flatten the results.</li>
 *   <li>{@code orElseThrow()}: the value, or {@code NoSuchElementException} (or your exception) if empty.</li>
 *   <li>{@code thenApply}: transform the result when it arrives (map).</li>
 *   <li>{@code allOf}: completes when all complete (result is {@code Void}; read each future with {@code join()}).</li>
 *   <li>{@code exceptionally(fn)}: replace a failure with a fallback (بديل احتياطي عند الفشل) value.</li>
 *   <li>{@code completeOnTimeout(v, d)} (Java 9): completes with a default value if not done in time.</li>
 *   <li>Bit tricks: {@code >>>} is an unsigned shift; {@code Integer.bitCount}/{@code numberOfLeadingZeros} work on raw bits.</li>
 * </ul>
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
                        .exceptionally(t -> Optional.empty())) // recover per branch BEFORE fan-in (تجميع نتائج عدة مهام)
                .toList();
        return CompletableFuture.allOf(calls.toArray(CompletableFuture[]::new))
                .thenApply(v -> calls.stream().map(CompletableFuture::join).flatMap(Optional::stream)
                        .max(Comparator.comparing(Quote::rate).thenComparing(Quote::provider, Comparator.reverseOrder()))
                        .orElseThrow(NoQuoteException::new));
    }
}
