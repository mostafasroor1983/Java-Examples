package module03.p05_usecases;

import java.util.*;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code new LinkedHashMap<>(16, 0.75f, true)}: access order; {@code get} moves an entry to the end.</li>
 *   <li>{@code removeEldestEntry(eldest)}: return true to evict the oldest entry after each put (LRU).</li>
 *   <li>{@code entrySet().iterator()} + {@code it.remove()}: remove entries while walking in order.</li>
 *   <li>{@code merge(k, 1, Integer::sum)}: counting in one call; keeps the key's original position.</li>
 *   <li>{@code groupingBy(identity(), LinkedHashMap::new, counting())}: counts that keep first-seen order.</li>
 * </ul>
 */
public final class LinkedHashMapUseCases {
    private LinkedHashMapUseCases() {
    }

    /**
     * Use case 1: a bounded LRU cache, e.g. recently used FX rates (سعر صرف العملة). Not thread-safe (آمن عند الاستخدام من عدة خيوط معاً).
     */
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

    /**
     * Use case 2: quantities per item, in the order the customer first added each item.
     */
    public static Map<String, Integer> basket(List<String> addedItems) {
        // maintain the insertion order
        Map<String, Integer> quantities = new LinkedHashMap<>();
        for (String item : addedItems) {
            quantities.merge(item, 1, Integer::sum);   // re-adding keeps the item's original position
        }
        return quantities;
    }

    /**
     * Use case 3: remembers idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) for {@code ttlMillis}. A key seen again within the TTL (مدة الصلاحية قبل الحذف التلقائي) is a duplicate.
     * The clock is injected so tests are deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل). Not thread-safe.
     */
    public static final class ExpiringKeyStore {
        private final Map<String, Long> firstSeenAt = new LinkedHashMap<>(); // insertion order = time order
        private final long ttlMillis;
        private final LongSupplier clock;

        public ExpiringKeyStore(long ttlMillis, LongSupplier clock) {
            this.ttlMillis = ttlMillis;
            this.clock = clock;
        }

        /**
         * @return true if the key is new (process the request), false if it is a duplicate within the TTL
         */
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

    /**
     * Use case 4: the first reference that occurs exactly once, e.g. an unmatched item in a settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) file.
     */
    public static Optional<String> firstUniqueOld(List<String> references) {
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

    public static Optional<String> firstUnique(List<String> references) {
        LinkedHashMap<String, Long> map = references.stream()
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));

        return map.entrySet()
                .stream()
                .filter(entry -> entry.getValue() == 1)
                .map(Map.Entry::getKey)
                .findFirst();
    }


    //
    public static int firstUniqueIndex(String str) {
        if (Objects.isNull(str))
            throw new IllegalArgumentException("Nulled Param.");

        Map<Character, List<Integer>> indexesMap = new LinkedHashMap<>();

        for (int i = 0; i < str.length(); i++) {
            indexesMap.computeIfAbsent(str.charAt(i), a -> new ArrayList<>()).add(i);
        }

        Optional<Integer> first = indexesMap.entrySet()
                .stream()
                .filter(entry -> entry.getValue().size() == 1)
                .map(entry -> entry.getValue().get(0))
                .findFirst();


        return first.orElse(-1);
    }

}
