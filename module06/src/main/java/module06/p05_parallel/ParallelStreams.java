package module06.p05_parallel;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

/**
 * Parallel streams run on the common ForkJoinPool. Rules:
 * - stateless (عديم الحالة), non-interfering, associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) operations only
 * - never mutate shared state from the lambda (use collect, not forEach-into-list)
 * - good for large, CPU-bound, splittable sources (ArrayList, arrays, ranges); bad for I/O, small data, LinkedList
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code parallel()}: runs on the shared ForkJoinPool; only for CPU-heavy work without side effects (أثر جانبي: تغيير حالة خارج الدالة).</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (required for parallel).</li>
 *   <li>{@code IntStream.range(a, b)}: a to b-1 ({@code rangeClosed} includes b).</li>
 *   <li>{@code boxed()}: converts a primitive stream to a stream of wrapper objects.</li>
 *   <li>{@code ForkJoinPool}: work-stealing (سرقة المهام: الخيط الفارغ يأخذ مهام غيره) pool; {@code fork()} schedules a subtask, {@code join()} waits for it.</li>
 * </ul>
 */
public final class ParallelStreams {
    private ParallelStreams() {
    }

    public static long sumRange(long n) {
        return LongStream.rangeClosed(1, n).parallel().sum();
    }

    /** BAD: shared ArrayList mutated from parallel forEach -> lost elements or AIOOBE. */
    public static List<Integer> collectBad(int n) {
        List<Integer> out = new ArrayList<>();
        java.util.stream.IntStream.range(0, n).parallel().forEach(out::add);
        return out;
    }

    /** GOOD: collect() merges thread-local containers. */
    public static List<Integer> collectGood(int n) {
        return java.util.stream.IntStream.range(0, n).parallel().boxed().collect(Collectors.toList());
    }

    /** reduce needs an identity and an associative op; BigDecimal.add qualifies. */
    public static BigDecimal totalParallel(List<BigDecimal> amounts) {
        return amounts.parallelStream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** BAD reduce: subtraction is not associative; parallel result differs from sequential. */
    public static long nonAssociativeReduce(List<Long> values, boolean parallel) {
        var s = parallel ? values.parallelStream() : values.stream();
        return s.reduce(0L, (a, b) -> a - b);
    }

    /** Running on a dedicated pool to avoid starving the common pool (the classic trick). */
    public static long sumOnDedicatedPool(long n, int parallelism) throws Exception {
        ForkJoinPool pool = new ForkJoinPool(parallelism);
        try {
            return pool.submit(() -> LongStream.rangeClosed(1, n).parallel().sum()).get();
        } finally {
            pool.shutdown();
        }
    }

    /** Ordered output is preserved with forEachOrdered / collect, not with forEach. */
    public static List<Integer> orderedParallel(int n) {
        return java.util.stream.IntStream.range(0, n).parallel().boxed().collect(Collectors.toList());
    }
}
