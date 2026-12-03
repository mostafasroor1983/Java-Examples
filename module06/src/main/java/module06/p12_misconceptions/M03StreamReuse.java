package module06.p12_misconceptions;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Misconception 3: "A Stream is a collection I can traverse twice."
 *
 * <p><b>Why it fails:</b> a stream is a one-shot pipeline over a source. After a terminal operation (عملية طرفية تشغّل الـStream) it is
 * consumed; a second terminal operation throws {@code IllegalStateException: stream has already been operated
 * upon or closed}. Storing a {@code Stream} in a field or returning it to several callers hits this.
 *
 * <p><b>Fix:</b> keep the source (a {@code List}) and open a new stream each time, or pass a
 * {@code Supplier<Stream<T>>}.
 *
 * <p><b>Takeaway:</b> collections store data; streams describe one computation over it.
 */
public final class M03StreamReuse {
    private M03StreamReuse() {
    }

    /** BAD: one stream, two terminal operations. */
    public static String badSummary(List<Integer> amounts) {
        Stream<Integer> s = amounts.stream().filter(a -> a > 0);
        long count = s.count();
        int max = s.max(Integer::compare).orElse(0);    // IllegalStateException
        return count + "/" + max;
    }

    /** GOOD: a fresh stream per question. */
    public static String goodSummary(List<Integer> amounts) {
        Supplier<Stream<Integer>> positives = () -> amounts.stream().filter(a -> a > 0);
        long count = positives.get().count();
        int max = positives.get().max(Integer::compare).orElse(0);
        return count + "/" + max;
    }
}
