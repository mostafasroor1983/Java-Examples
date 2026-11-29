package module12.p02_composition;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * thenApply (map), thenCompose (flatMap), thenCombine (zip two), allOf/anyOf (fan-in (تجميع نتائج عدة مهام)), thenAccept/thenRun (side effects (أثر جانبي: تغيير حالة خارج الدالة)).
 * Rule: thenCompose when the function returns a future; thenApply when it returns a value.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 *   <li>{@code supplyAsync}: without an executor it runs on the shared ForkJoinPool, which is bad for blocking calls.</li>
 *   <li>{@code thenCompose}: chain another async call (flatMap); avoids a future inside a future.</li>
 *   <li>{@code thenApply}: transform the result when it arrives (map).</li>
 *   <li>{@code thenCombine}: combine the results of two independent futures.</li>
 *   <li>{@code allOf}: completes when all complete (result is {@code Void}; read each future with {@code join()}).</li>
 *   <li>{@code anyOf}: completes with the first future to complete.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks (بديل احتياطي عند الفشل) and tests.</li>
 *   <li>Bit tricks: {@code >>>} is an unsigned shift; {@code Integer.bitCount}/{@code numberOfLeadingZeros} work on raw bits.</li>
 * </ul>
 */
public final class Composition {
    private Composition() {
    }

    public static CompletableFuture<BigDecimal> convert(CompletableFuture<BigDecimal> amount, BigDecimal rate) {
        return amount.thenApply(a -> a.multiply(rate));                    // map
    }

    /** BAD: thenApply with an async function yields a nested future. */
    public static CompletableFuture<CompletableFuture<BigDecimal>> nestedBad(CompletableFuture<String> accountId, java.util.function.Function<String, CompletableFuture<BigDecimal>> balanceOf) {
        return accountId.thenApply(balanceOf);
    }

    /** GOOD: thenCompose flattens. */
    public static CompletableFuture<BigDecimal> balanceOf(CompletableFuture<String> accountId, java.util.function.Function<String, CompletableFuture<BigDecimal>> balanceOf) {
        return accountId.thenCompose(balanceOf);                            // flatMap
    }

    /** Two independent calls in parallel, combined when both complete. */
    public static CompletableFuture<BigDecimal> amountInQuote(CompletableFuture<BigDecimal> amount, CompletableFuture<BigDecimal> rate) {
        return amount.thenCombine(rate, BigDecimal::multiply);              // zip
    }

    /** Fan-in: allOf returns Void; collect results via join after it completes (safe: all are done). */
    public static CompletableFuture<BigDecimal> total(List<CompletableFuture<BigDecimal>> balances) {
        return CompletableFuture.allOf(balances.toArray(CompletableFuture[]::new))
                .thenApply(v -> balances.stream().map(CompletableFuture::join).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** First provider to answer wins (anyOf) - type is Object, cast carefully. */
    public static CompletableFuture<BigDecimal> fastestQuote(List<CompletableFuture<BigDecimal>> quotes) {
        return CompletableFuture.anyOf(quotes.toArray(CompletableFuture[]::new)).thenApply(BigDecimal.class::cast);
    }

    /** supplyAsync on a given executor; never rely on the common pool for I/O. */
    public static <T> CompletableFuture<T> async(Supplier<T> body, Executor executor) {
        return CompletableFuture.supplyAsync(body, executor);
    }

    /** Sequential chain built from a list (fold): useful for ordered pipelines. */
    public static CompletableFuture<BigDecimal> applyFeesInOrder(BigDecimal amount, List<java.util.function.Function<BigDecimal, CompletableFuture<BigDecimal>>> fees) {
        CompletableFuture<BigDecimal> acc = CompletableFuture.completedFuture(amount);
        for (var fee : fees) acc = acc.thenCompose(fee);
        return acc;
    }
}
