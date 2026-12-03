package module02.p13_misconceptions;

import java.util.List;

/**
 * Misconception 5: "Records are deeply immutable (غير قابل للتغيير بعد الإنشاء)."
 *
 * <p><b>Why it fails:</b> a record's fields are {@code final}, but a {@code List} component is stored as given
 * and returned as is by the accessor. The caller's list and the record share one object, so a batch can
 * change after it was "approved".
 *
 * <p><b>Fix:</b> a compact constructor that replaces the component with an immutable copy.
 *
 * <p><b>Takeaway:</b> records are shallowly immutable. Copy every mutable (قابل للتغيير بعد الإنشاء) component (lists, maps, arrays,
 * {@code Date}) in the compact constructor.
 */
public final class M05RecordsAreDeeplyImmutable {
    private M05RecordsAreDeeplyImmutable() {
    }

    /** BAD: keeps the caller's list. */
    public record BadBatch(String id, List<String> paymentIds) {
    }

    /** GOOD: compact constructor copies (and rejects nulls). */
    public record GoodBatch(String id, List<String> paymentIds) {
        public GoodBatch {
            paymentIds = List.copyOf(paymentIds);
        }
    }
}
