package module02.p13_misconceptions;

import java.math.BigDecimal;

/**
 * Misconception 2: "A subclass can add a field and still be equal to its parent."
 *
 * <p><b>Why it fails:</b> {@code equals} must be symmetric. A plain {@code Amount(10)} says it equals a
 * {@code TaggedAmount(10, "fee")} (it only checks the number), but the tagged one says no (it also checks the
 * tag). Collections now behave differently depending on which object calls {@code equals}.
 *
 * <p><b>Fix:</b> make value classes {@code final} (records are final), and add extra data by composition (التركيب: بناء الكائن من كائنات أخرى):
 * a {@code Fee(Amount amount, String tag)}.
 *
 * <p><b>Takeaway:</b> there is no way to extend an instantiable class with a new value field and keep the
 * equals contract (عقد: ما تضمنه الدالة للمستدعي) (Effective Java item 10). Compose instead.
 */
public final class M02SubclassEquality {
    private M02SubclassEquality() {
    }

    // ---- BAD --------------------------------------------------------------------------------------------
    public static class Amount {
        protected final BigDecimal value;

        public Amount(BigDecimal value) {
            this.value = value;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Amount other && value.equals(other.value);
        }

        @Override
        public int hashCode() {
            return value.hashCode();
        }
    }

    public static final class TaggedAmount extends Amount {
        private final String tag;

        public TaggedAmount(BigDecimal value, String tag) {
            super(value);
            this.tag = tag;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof TaggedAmount other && value.equals(other.value) && tag.equals(other.tag);
        }

        @Override
        public int hashCode() {
            return 31 * value.hashCode() + tag.hashCode();
        }
    }

    // ---- GOOD -------------------------------------------------------------------------------------------
    public record Money(BigDecimal value) {
    }

    /** Composition: a fee HAS an amount; it is not a special kind of amount. */
    public record Fee(Money amount, String tag) {
    }
}
