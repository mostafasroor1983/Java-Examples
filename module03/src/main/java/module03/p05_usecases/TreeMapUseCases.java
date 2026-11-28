package module03.p05_usecases;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * {@link TreeMap}: keys kept sorted (red-black tree, O(log n)), with "nearest key" and range queries.
 *
 * <ol>
 *   <li><b>Bracket lookup</b>: the fee tier for an amount with {@code floorEntry} ("largest key &lt;= amount").</li>
 *   <li><b>Range query</b>: total of transactions between two dates with {@code subMap}.</li>
 *   <li><b>Advanced - order book</b>: price levels sorted ascending (asks) and descending (bids); a market buy
 *   walks the cheapest asks with {@code firstEntry}/{@code pollFirstEntry}.</li>
 *   <li><b>Advanced - interval overlap</b>: reject a maintenance window that overlaps a booked one by looking
 *   only at its two neighbours ({@code floorEntry}/{@code ceilingEntry}), O(log n).</li>
 * </ol>
 */
public final class TreeMapUseCases {
    private TreeMapUseCases() {
    }

    public record Fill(long priceCents, long quantity) {
    }

    /** Use case 1: fee tiers keyed by the lower bound of each amount bracket. */
    public static final class FeeSchedule {
        private final NavigableMap<BigDecimal, BigDecimal> feeByLowerBound = new TreeMap<>();

        /** Amounts from {@code lowerBound} up to the next tier pay {@code fee}. */
        public FeeSchedule tier(BigDecimal lowerBound, BigDecimal fee) {
            feeByLowerBound.put(lowerBound, fee);
            return this;
        }

        public BigDecimal feeFor(BigDecimal amount) {
            Map.Entry<BigDecimal, BigDecimal> tier = feeByLowerBound.floorEntry(amount);
            if (tier == null) {
                throw new IllegalArgumentException("no tier covers " + amount);
            }
            return tier.getValue();
        }
    }

    /** Use case 2: daily totals keyed by date; sum an inclusive date range. */
    public static BigDecimal totalBetween(NavigableMap<LocalDate, BigDecimal> dailyTotals,
                                          LocalDate fromInclusive, LocalDate toInclusive) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : dailyTotals.subMap(fromInclusive, true, toInclusive, true).values()) {
            sum = sum.add(v);                          // only the keys in range are visited
        }
        return sum;
    }

    /** Use case 3: a minimal order book (price in cents -> resting quantity). Not thread-safe. */
    public static final class OrderBook {
        private final NavigableMap<Long, Long> asks = new TreeMap<>();                           // cheapest first
        private final NavigableMap<Long, Long> bids = new TreeMap<>(Comparator.reverseOrder()); // highest first

        public void addAsk(long priceCents, long quantity) {
            asks.merge(priceCents, quantity, Long::sum);  // same price level aggregates
        }

        public void addBid(long priceCents, long quantity) {
            bids.merge(priceCents, quantity, Long::sum);
        }

        public Long bestAsk() {
            return asks.isEmpty() ? null : asks.firstKey();
        }

        public Long bestBid() {
            return bids.isEmpty() ? null : bids.firstKey(); // firstKey of a reversed map = highest price
        }

        /** Buys up to {@code quantity}, cheapest asks first; returns the fills (may be partial if the book runs dry). */
        public List<Fill> marketBuy(long quantity) {
            List<Fill> fills = new ArrayList<>();
            long remaining = quantity;
            while (remaining > 0 && !asks.isEmpty()) {
                Map.Entry<Long, Long> level = asks.firstEntry();
                long take = Math.min(remaining, level.getValue());
                fills.add(new Fill(level.getKey(), take));
                remaining -= take;
                if (take == level.getValue()) {
                    asks.pollFirstEntry();             // level fully consumed
                } else {
                    asks.put(level.getKey(), level.getValue() - take);
                }
            }
            return fills;
        }
    }

    /** Use case 4: non-overlapping booked windows, keyed by start (end exclusive). */
    public static final class MaintenanceCalendar {
        private final NavigableMap<Long, Long> endByStart = new TreeMap<>();

        /** Books [start, end) if it overlaps nothing. @return false if it overlaps an existing window. */
        public boolean book(long start, long end) {
            if (end <= start) {
                throw new IllegalArgumentException("end must be after start");
            }
            Map.Entry<Long, Long> before = endByStart.floorEntry(start);  // latest window starting at/before us
            if (before != null && before.getValue() > start) {
                return false;                          // it is still running when we start
            }
            Map.Entry<Long, Long> after = endByStart.ceilingEntry(start); // earliest window starting at/after us
            if (after != null && after.getKey() < end) {
                return false;                          // it starts before we finish
            }
            endByStart.put(start, end);
            return true;
        }

        public int size() {
            return endByStart.size();
        }
    }
}
