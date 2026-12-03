package module02.p13_misconceptions;

import java.util.Objects;

/**
 * Misconception 1: "Overriding equals is enough."
 *
 * <p><b>Why it fails:</b> {@code HashSet}/{@code HashMap} first pick a bucket (خانة في جدول التجزئة) by {@code hashCode()}, then call
 * {@code equals} only inside that bucket. Two equal ids with different identity hash codes land in different
 * buckets, so the set keeps a "duplicate" payment and {@code contains} answers {@code false}.
 *
 * <p><b>Fix:</b> override both, from the same fields (or use a record, which generates both).
 *
 * <p><b>Takeaway:</b> equal objects MUST have equal hash codes; the reverse is not required.
 */
public final class M01EqualsWithoutHashCode {
    private M01EqualsWithoutHashCode() {
    }

    /** BAD: equals by value, hashCode by identity (inherited from Object). */
    public static final class BadPaymentId {
        private final String value;

        public BadPaymentId(String value) {
            this.value = value;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof BadPaymentId other && value.equals(other.value);
        }
    }

    /** GOOD: equals and hashCode use the same field. */
    public static final class GoodPaymentId {
        private final String value;

        public GoodPaymentId(String value) {
            this.value = value;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof GoodPaymentId other && value.equals(other.value);
        }

        @Override
        public int hashCode() {
            return Objects.hash(value);
        }
    }
}
