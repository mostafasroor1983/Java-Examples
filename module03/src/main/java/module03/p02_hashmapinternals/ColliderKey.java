package module03.p02_hashmapinternals;

import java.util.Objects;

/**
 * Key whose hashCode is constant: every entry lands in the same bucket (خانة في جدول التجزئة).
 * Once the bucket has 8+ nodes and table >= 64 the bucket becomes a red-black tree (شجرة حمراء-سوداء متوازنة).
 * Because ColliderKey implements Comparable, lookups in the treeified (تحويل سلسلة الدلو إلى شجرة) bucket are O(log n)
 * instead of O(n). Without Comparable, HashMap falls back to identity/class-name tiebreaks.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparable}: lets HashMap order keys inside a treeified bucket, so colliding keys are found in O(log n) instead of a scan.</li>
 * </ul>
 */
public record ColliderKey(String id) implements Comparable<ColliderKey> {
    public ColliderKey {
        Objects.requireNonNull(id);
    }

    @Override
    public int hashCode() {
        return 42;
    }

    @Override
    public int compareTo(ColliderKey o) {
        return id.compareTo(o.id);
    }
}
