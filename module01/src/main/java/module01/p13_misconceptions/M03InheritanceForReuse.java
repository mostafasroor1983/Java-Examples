package module01.p13_misconceptions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Misconception 3: "Inheritance (الوراثة من صنف أب) is the way to reuse code."
 *
 * <p><b>Why it fails:</b> a subclass depends on how the parent is implemented, not just on what it promises.
 * Here {@code AuditBase.addAll} happens to call {@code add} for each item. The subclass counts in both
 * methods, so every item added through {@code addAll} is counted twice. The child broke because of an internal
 * detail of the parent that could change in any release (the "fragile base class" problem; the JDK's own
 * {@code HashSet}/{@code ArrayList} differ in exactly this kind of self-use).
 *
 * <p><b>Fix:</b> composition (التركيب: بناء الكائن من كائنات أخرى): wrap a list and forward calls. The wrapper only depends on the public contract (عقد: ما تضمنه الدالة للمستدعي).
 *
 * <p><b>Takeaway:</b> inherit only for a true "is-a" with a parent designed for extension; otherwise compose.
 */
public final class M03InheritanceForReuse {
    private M03InheritanceForReuse() {
    }

    /** A parent class whose {@code addAll} happens to call {@code add} (an internal detail). */
    public static class AuditBase {
        private final List<String> items = new ArrayList<>();

        public void add(String item) {
            items.add(item);
        }

        public void addAll(Collection<String> more) {
            for (String s : more) {
                add(s);               // self-use: not part of the documented contract
            }
        }

        public int size() {
            return items.size();
        }
    }

    /** BAD: counts in both methods, so every item added through addAll is counted twice. */
    public static final class BadCountingLog extends AuditBase {
        private int added;

        @Override
        public void add(String item) {
            added++;
            super.add(item);
        }

        @Override
        public void addAll(Collection<String> more) {
            added += more.size();
            super.addAll(more);      // calls our add() again for each item
        }

        public int added() {
            return added;
        }
    }

    /** GOOD: holds the base instead of extending it, so its self-use cannot affect the count. */
    public static final class GoodCountingLog {
        private final AuditBase delegate = new AuditBase();
        private int added;

        public void add(String item) {
            added++;
            delegate.add(item);
        }

        public void addAll(Collection<String> more) {
            added += more.size();
            delegate.addAll(more);   // the delegate's internal add() is not ours
        }

        public int added() {
            return added;
        }

        public int size() {
            return delegate.size();
        }
    }
}
