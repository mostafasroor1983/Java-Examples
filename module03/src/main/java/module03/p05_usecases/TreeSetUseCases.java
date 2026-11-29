package module03.p05_usecases;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * {@link TreeSet}: unique elements kept sorted (O(log n)), with "nearest element" queries.
 *
 * <ol>
 *   <li><b>Sorted distinct values</b>: the currencies a customer used, unique and alphabetical.</li>
 *   <li><b>Next available</b>: the next settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) date on or after today with {@code ceiling}.</li>
 *   <li><b>Advanced - near-duplicate detection</b>: flag a card payment if a payment with the same card and amount
 *   happened within a time window, checking only the nearest timestamps ({@code floor}/{@code ceiling}).</li>
 *   <li><b>Advanced - live leaderboard with a custom comparator</b>: merchants (التاجر) ranked by volume. The comparator
 *   must break ties, otherwise two merchants with equal volume are "equal" and one silently disappears; and an
 *   element must be removed before its sort key changes.</li>
 * </ol>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ceiling(e)} / {@code floor(e)}: nearest element &gt;= e / &lt;= e, or {@code null}.</li>
 *   <li>{@code higher(e)} / {@code lower(e)}: strict versions (&gt; e / &lt; e).</li>
 *   <li>TreeSet treats {@code compare(a, b) == 0} as a duplicate, so a comparator needs a tie-breaker.</li>
 *   <li>Changing an element's sort key while it is inside a TreeSet corrupts it: remove, change, re-add.</li>
 * </ul>
 */
public final class TreeSetUseCases {
    private TreeSetUseCases() {
    }

    public record CardPayment(String id, String card, long amountCents, long epochMillis) {
    }

    /**
     * Use case 1: distinct values in sorted order.
     */
    public static List<String> distinctSortedCurrencies(Collection<String> currenciesUsed) {
        return List.copyOf(new TreeSet<>(currenciesUsed)); // duplicates removed, natural order
    }

    /**
     * Use case 2: the first settlement date that is on or after {@code day}, if any.
     */
    public static Optional<LocalDate> nextSettlementDateOld(Collection<LocalDate> settlementDates, LocalDate day) {
        NavigableSet<LocalDate> dates = new TreeSet<>(settlementDates);
        return Optional.ofNullable(dates.ceiling(day)); // smallest element >= day
    }

    public static Optional<LocalDate> nextSettlementDate(Collection<LocalDate> settlementDates, LocalDate day) {
        NavigableSet<LocalDate> settlementDatesSet = new TreeSet<>(settlementDates);

        // Returns the least element in this set greater than or equal to the given element,
        return Optional.ofNullable(settlementDatesSet.ceiling(day));
    }

    /**
     * Use case 3: ids of payments that have an earlier or later payment with the same card and amount within
     * {@code windowMillis}. Payments may arrive out of time order.
     */
    public static List<String> suspectedDuplicates(List<CardPayment> payments, long windowMillis) {
        record Key(String card, long amountCents) {
        }
        record Stamp(Key key, long epochMillis) {
        }
        Map<Key, NavigableSet<Long>> timesByKey = new HashMap<>();
        Set<Stamp> sameInstant = new HashSet<>();      // a set keeps one copy of equal times: track exact repeats apart
        for (CardPayment p : payments) {
            Key key = new Key(p.card(), p.amountCents());
            if (!timesByKey.computeIfAbsent(key, k -> new TreeSet<>()).add(p.epochMillis())) {
                sameInstant.add(new Stamp(key, p.epochMillis()));
            }
        }
        List<String> flagged = new ArrayList<>();
        for (CardPayment p : payments) {
            NavigableSet<Long> times = timesByKey.get(new Key(p.card(), p.amountCents()));
            Long before = times.lower(p.epochMillis());   // nearest strictly earlier
            Long after = times.higher(p.epochMillis());   // nearest strictly later
            boolean near = sameInstant.contains(new Stamp(new Key(p.card(), p.amountCents()), p.epochMillis()))
                    || (before != null && p.epochMillis() - before <= windowMillis)
                    || (after != null && after - p.epochMillis() <= windowMillis);
            if (near) {
                flagged.add(p.id());
            }
        }
        return flagged;
    }

    /**
     * Use case 4: merchants ranked by volume, highest first. Not thread-safe (آمن عند الاستخدام من عدة خيوط معاً).
     */
    public static final class MerchantLeaderboard {
        private record Entry(String merchant, long volumeCents) {
        }

        private final Map<String, Long> volumeByMerchant = new HashMap<>();
        private final NavigableSet<Entry> ranking = new TreeSet<>(
                Comparator.comparingLong(Entry::volumeCents).reversed()
                        .thenComparing(Entry::merchant));     // tie-breaker: keeps equal volumes distinct

        public void record(String merchant, long amountCents) {
            Long old = volumeByMerchant.get(merchant);
            if (old != null) {
                ranking.remove(new Entry(merchant, old));     // remove BEFORE the key changes, or it is lost in the tree
            }
            long updated = (old == null ? 0 : old) + amountCents;
            volumeByMerchant.put(merchant, updated);
            ranking.add(new Entry(merchant, updated));
        }

        public List<String> top(int n) {
            return ranking.stream().limit(n).map(Entry::merchant).toList();
        }

        public int size() {
            return ranking.size();
        }
    }
}
