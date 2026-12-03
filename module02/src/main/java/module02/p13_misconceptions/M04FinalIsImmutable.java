package module02.p13_misconceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 4: "A final field makes the object immutable (غير قابل للتغيير بعد الإنشاء)."
 *
 * <p><b>Why it fails:</b> {@code final} freezes the reference, not the object it points to. A {@code final
 * List} can still be added to, both by the class and by whoever passed the list in (aliasing (تعدد المراجع إلى الكائن نفسه): two names for
 * the same object).
 *
 * <p><b>Fix:</b> copy mutable (قابل للتغيير بعد الإنشاء) inputs on the way in ({@code List.copyOf}) so nobody else holds a reference to
 * your state, and never hand out the mutable original.
 *
 * <p><b>Takeaway:</b> immutable = final fields + no mutators + no shared mutable components.
 */
public final class M04FinalIsImmutable {
    private M04FinalIsImmutable() {
    }

    /** BAD: final, but stores the caller's list. */
    public static final class BadApprovers {
        private final List<String> names;

        public BadApprovers(List<String> names) {
            this.names = names;
        }

        public List<String> names() {
            return names;
        }
    }

    /** GOOD: a private immutable copy. */
    public static final class GoodApprovers {
        private final List<String> names;

        public GoodApprovers(List<String> names) {
            this.names = List.copyOf(names);
        }

        public List<String> names() {
            return names;
        }
    }

    /** Helper for tests: a mutable list the caller keeps. */
    public static List<String> mutable(String... names) {
        return new ArrayList<>(List.of(names));
    }
}
