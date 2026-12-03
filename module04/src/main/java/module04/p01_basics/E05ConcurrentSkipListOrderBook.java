package module04.p01_basics;

import java.util.Map;
import java.util.NavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * Simple example 5: {@link ConcurrentSkipListMap}, a thread-safe (آمن عند الاستخدام من عدة خيوط معاً) SORTED map (the concurrent TreeMap).
 *
 * <p>Keys stay sorted while many threads write, so "best price" and "all prices up to X" are easy:
 * {@code firstKey()}, {@code headMap(...)}. Operations are O(log n).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code subMap}/{@code headMap}/{@code tailMap}: live views of a key range in a sorted map.</li>
 *   <li>{@code firstEntry()}/{@code pollFirstEntry()}: smallest entry of a sorted map; the poll version removes it.</li>
 *   <li>{@code ConcurrentSkipListMap}: thread-safe sorted map with navigation methods.</li>
 * </ul>
 */
public final class E05ConcurrentSkipListOrderBook {
    private final NavigableMap<Long, Long> asks = new ConcurrentSkipListMap<>(); // price in cents -> quantity

    public void addAsk(long priceCents, long quantity) {
        asks.merge(priceCents, quantity, Long::sum);   // same price: quantities add up
    }

    /**
     * Lowest ask price, or null if the book is empty.
     */
    public Long bestAsk() {
        Map.Entry<Long, Long> first = asks.firstEntry();
        return first == null ? null : first.getKey();
    }


    // largest ask price, or null is book is empty
    public Long worstAsk() {
        Map.Entry<Long, Long> last = asks.lastEntry();
        return last == null ? null : last.getKey();
    }

    /**
     * Total quantity offered at or below {@code maxPriceCents}.
     */
    public long quantityUpTo(long maxPriceCents) {
        long total = 0;
        for (long q : asks.headMap(maxPriceCents, true).values()) {
            total += q;
        }
        return total;
    }

    // the quantity of all items where their prices equal or larger than minPriceCents
    public long quantityDownTo(long minPriceCents) {
        long total = 0;
        for (long q : asks.tailMap(minPriceCents, true).values()) {
            total += q;
        }
        return total;
    }


    public long quantityBetween(long start, long end) {
        if (start > end)
            throw new IllegalArgumentException("Start should be more than end.");

        Long totalQuantity = asks.subMap(start, true, end, true)
                .values()
                .stream()
                .reduce(0L, Long::sum);

        return totalQuantity;
    }
}
