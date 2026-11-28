package module03.p05_usecases;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/**
 * {@link LinkedHashMap}: a HashMap that remembers order (insertion order by default, or access order).
 *
 * <ol>
 *   <li><b>LRU cache</b>: access order + {@code removeEldestEntry} evicts the least recently used entry.</li>
 *   <li><b>Keep insertion order</b>: merge basket quantities while showing items in the order first added.</li>
 *   <li><b>Advanced - time-based expiry</b>: an idempotency-key store where insertion order is time order, so
 *   expired keys are always at the head and are purged from there in O(expired), never by scanning everything.</li>
 *   <li><b>Advanced - first non-repeating element</b>: the first payment reference that appears exactly once,
 *   in one counting pass plus a walk in first-seen order.</li>
 * </ol>
 */
public final class LinkedHashMapUseCases {
    private LinkedHashMapUseCases() {
    }

    /** Use case 1: a bounded LRU cache, e.g. recently used FX rates. Not thread-safe. */
    public static final class LruCache<K, V> extends LinkedHashMap<K, V> {
        private static final long serialVersionUID = 1L;
        private final int capacity;

        public LruCache(int capacity) {
            super(16, 0.75f, true);                    // true = access order: get() moves the entry to the end
            if (capacity <= 0) {
                throw new IllegalArgumentException("capacity must be > 0");
            }
            this.capacity = capacity;
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
            return size() > capacity;                  // eldest = least recently used
        }
    }

    /** Use case 2: quantities per item, in the order the customer first added each item. */
    public static Map<String, Integer> basket(List<String> addedItems) {
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (String item : addedItems) {
            quantities.merge(item, 1, Integer::sum);   // re-adding keeps the item's original position
        }
        return quantities;
    }

    /**
     * Use case 3: remembers idempotency keys for {@code ttlMillis}. A key seen again within the TTL is a duplicate.
     * The clock is injected so tests are deterministic. Not thread-safe.
     */
    public static final class ExpiringKeyStore {
        private final Map<String, Long> firstSeenAt = new LinkedHashMap<>(); // insertion order = time order
        private final long ttlMillis;
        private final LongSupplier clock;

        public ExpiringKeyStore(long ttlMillis, LongSupplier clock) {
            this.ttlMillis = ttlMillis;
            this.clock = clock;
        }

        /** @return true if the key is new (process the request), false if it is a duplicate within the TTL */
        public boolean firstTime(String key) {
            long now = clock.getAsLong();
            purgeExpired(now);
            return firstSeenAt.putIfAbsent(key, now) == null; // putIfAbsent keeps the original position and time
        }

        private void purgeExpired(long now) {
            Iterator<Map.Entry<String, Long>> it = firstSeenAt.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue() < ttlMillis) {
                    break;                             // everything after this is newer: stop early
                }
                it.remove();
            }
        }

        public int size() {
            return firstSeenAt.size();
        }
    }

    /** Use case 4: the first reference that occurs exactly once, e.g. an unmatched item in a settlement file. */
    public static Optional<String> firstUnique(List<String> references) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String r : references) {
            counts.merge(r, 1, Integer::sum);
        }
        for (Map.Entry<String, Integer> e : counts.entrySet()) { // walks in first-seen order
            if (e.getValue() == 1) {
                return Optional.of(e.getKey());
            }
        }
        return Optional.empty();
    }
}
