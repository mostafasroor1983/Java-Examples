package module04.p01_basics;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple example 1: {@link ConcurrentHashMap}, a map many threads can update at the same time.
 *
 * <p>Rule: do each update in ONE call ({@code merge}, {@code putIfAbsent}, {@code compute}). Two calls
 * ({@code get} then {@code put}) can be interleaved by another thread.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class E01ConcurrentHashMapBasics {
    private E01ConcurrentHashMapBasics() {
    }

    /**
     * Counts payments per merchant (التاجر); safe to call from many threads.
     */
    public static final class MerchantCounter {
        private final Map<String, Long> counts = new ConcurrentHashMap<>();

        //Thread safe record version
        public void record(String merchant) {
            counts.merge(merchant, 1L, Long::sum);    // "add 1, or start at 1" in one atomic step
        }

        // another thread can interleave and make lost update.
        public void notThreadSafeRecord(String merchant) {
            Long value = counts.get(merchant);
            if (value != null)
                counts.put(merchant, value + 1);
            else
                counts.put(merchant, 1L);
        }


        public long count(String merchant) {
            return counts.getOrDefault(merchant, 0L);
        }

    }

    /**
     * Stores the first FX rate (سعر صرف العملة) received for a pair; later ones are ignored.
     */
    public static final class FirstRateWins {
        private final Map<String, BigDecimal> rates = new ConcurrentHashMap<>();

        /**
         * @return true if this rate was stored, false if a rate already existed
         */
        public boolean offer(String pair, BigDecimal rate) {
            return rates.putIfAbsent(pair, rate) == null;
        }

        // 2 threads can be interleaved leading to lost update
        public boolean notThreadSafeOffer(String pair, BigDecimal rate) {
            BigDecimal existingRate = rates.get(pair);
            if (existingRate != null)
                return false;
            else {
                rates.put(pair, rate);
                return true;
            }
        }

        public BigDecimal rate(String pair) {
            return rates.get(pair);
        }
    }
}
