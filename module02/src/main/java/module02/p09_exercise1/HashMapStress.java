package module02.p09_exercise1;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.IntFunction;

/**
 * Stress probe for key types: puts {@code count} keys in a {@link HashMap}, then looks each one up with a
 * <em>new but equal</em> key instance and counts the misses.
 *
 * <ul>
 *   <li>Correct equals/hashCode ({@link PaymentRefFixed}): 0 misses.</li>
 *   <li>equals without hashCode ({@link PaymentRef}): almost every lookup misses, because each instance gets its
 *   own identity hash, so the equal key is searched in the wrong bucket (خانة في جدول التجزئة).</li>
 * </ul>
 */
public final class HashMapStress {

    private HashMapStress() {
    }

    /**
     * @param count      number of distinct keys
     * @param keyFactory builds key {@code i}; called twice per index, so it must return a new instance each time
     * @return how many lookups with an equal key returned {@code null}
     */
    public static <K> int countLookupMisses(int count, IntFunction<K> keyFactory) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0");
        }
        Map<K, Integer> map = new HashMap<>();
        for (int i = 0; i < count; i++) {
            map.put(keyFactory.apply(i), i);
        }
        int misses = 0;
        for (int i = 0; i < count; i++) {
            if (Objects.isNull(map.get(keyFactory.apply(i)))) {
                misses++;
            }
        }
        return misses;
    }
}
