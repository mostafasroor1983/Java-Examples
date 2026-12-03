package module15.p19_misconceptions;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Misconception 2: "A LinkedHashMap with removeEldestEntry is an LRU cache."
 *
 * <p><b>Why it fails:</b> the default {@code LinkedHashMap} keeps INSERTION order, so "eldest" means "first
 * inserted", not "least recently used". The hottest FX rate (سعر صرف العملة), read on every request, is evicted just because it
 * was loaded first (that is FIFO, not LRU).
 *
 * <p><b>Fix:</b> the three-argument constructor with {@code accessOrder = true}: {@code get} moves the entry to
 * the end. (Not thread-safe (آمن عند الاستخدام من عدة خيوط معاً): wrap with a lock or use Caffeine in production.)
 *
 * <p><b>Takeaway:</b> LRU needs access order; one constructor flag makes the difference.
 */
public final class M02LruAccessOrder {
    private M02LruAccessOrder() {
    }

    /** BAD: FIFO eviction. */
    public static <K, V> Map<K, V> badCache(int capacity) {
        return new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        };
    }

    /** GOOD: LRU eviction. */
    public static <K, V> Map<K, V> goodCache(int capacity) {
        return new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > capacity;
            }
        };
    }
}
