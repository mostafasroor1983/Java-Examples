package module18.misconceptions;

import java.time.Instant;
import java.util.Date;

/**
 * Misconception 2 (EJ item 50): "Validating constructor arguments is enough."
 *
 * <p><b>Why it fails:</b> {@code Date} is mutable (قابل للتغيير بعد الإنشاء). The constructor checks {@code start <= end} and stores the
 * caller's objects; afterwards the caller calls {@code end.setTime(0)} and the "validated" period now ends before
 * it starts. (A concurrent caller can even change it between the check and the store: TOCTOU, time-of-check to
 * time-of-use.)
 *
 * <p><b>Fix:</b> copy mutable arguments FIRST, then validate the copies; or better, use immutable (غير قابل للتغيير بعد الإنشاء) types
 * ({@code Instant}) so no copy is needed.
 *
 * <p><b>Takeaway:</b> copy, then validate, and prefer immutable parameter types.
 */
public final class M02CopyBeforeValidate {
    private M02CopyBeforeValidate() {
    }

    /** BAD. */
    public static final class BadPeriod {
        private final Date start;
        private final Date end;

        public BadPeriod(Date start, Date end) {
            if (start.after(end)) {
                throw new IllegalArgumentException("start after end");
            }
            this.start = start;
            this.end = end;
        }

        public boolean isValid() {
            return !start.after(end);
        }
    }

    /** GOOD: immutable types make the problem disappear. */
    public record GoodPeriod(Instant start, Instant end) {
        public GoodPeriod {
            if (start.isAfter(end)) {
                throw new IllegalArgumentException("start after end");
            }
        }

        /** If you must accept Date: copy first, then validate. */
        public static GoodPeriod of(Date start, Date end) {
            return new GoodPeriod(start.toInstant(), end.toInstant());
        }
    }
}
