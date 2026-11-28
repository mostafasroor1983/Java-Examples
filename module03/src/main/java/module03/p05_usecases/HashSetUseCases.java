package module03.p05_usecases;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * {@link HashSet}: unique elements with O(1) average {@code add}/{@code contains}. No ordering.
 *
 * <ol>
 *   <li><b>Deduplication</b>: skip payment events already processed ({@code add} returns false for a duplicate).</li>
 *   <li><b>Membership check</b>: reject transfers to blocked countries.</li>
 *   <li><b>Advanced - set algebra for reconciliation</b>: matched, missing-at-bank and missing-in-ledger with
 *   {@code retainAll}/{@code removeAll} on copies, O(n + m).</li>
 *   <li><b>Advanced - longest streak</b>: the longest run of consecutive active days in O(n) without sorting:
 *   only start counting at a day whose previous day is absent.</li>
 * </ol>
 */
public final class HashSetUseCases {
    private HashSetUseCases() {
    }

    public record Transfer(String id, String destinationCountry) {
    }

    /** Result of comparing the ledger's references with the bank statement's references. Sorted for readability. */
    public record Reconciliation(Set<String> matched, Set<String> missingAtBank, Set<String> missingInLedger) {
    }

    /** Use case 1: process each event id once, in arrival order, ignoring redeliveries. */
    public static List<String> processOnce(List<String> deliveredEventIds) {
        Set<String> seen = new HashSet<>();
        List<String> processed = new ArrayList<>();
        for (String id : deliveredEventIds) {
            if (seen.add(id)) {                        // false = already seen, so skip it
                processed.add(id);
            }
        }
        return processed;
    }

    /** Use case 2: the transfers that must be blocked because of their destination country. */
    public static List<Transfer> blocked(List<Transfer> transfers, Set<String> blockedCountries) {
        Set<String> blockedSet = new HashSet<>(blockedCountries); // O(1) contains, whatever set the caller passed
        List<Transfer> result = new ArrayList<>();
        for (Transfer t : transfers) {
            if (blockedSet.contains(t.destinationCountry())) {
                result.add(t);
            }
        }
        return result;
    }

    /** Use case 3: compare two sets of references. The inputs are not modified (we work on copies). */
    public static Reconciliation reconcile(Collection<String> ledgerRefs, Collection<String> bankRefs) {
        Set<String> ledger = new HashSet<>(ledgerRefs);
        Set<String> bank = new HashSet<>(bankRefs);

        Set<String> matched = new HashSet<>(ledger);
        matched.retainAll(bank);                       // intersection
        Set<String> missingAtBank = new HashSet<>(ledger);
        missingAtBank.removeAll(bank);                 // ledger minus bank
        Set<String> missingInLedger = new HashSet<>(bank);
        missingInLedger.removeAll(ledger);             // bank minus ledger

        return new Reconciliation(new TreeSet<>(matched), new TreeSet<>(missingAtBank), new TreeSet<>(missingInLedger));
    }

    /** Use case 4: length of the longest run of consecutive days in {@code activeDays} (duplicates allowed). */
    public static int longestStreak(Collection<LocalDate> activeDays) {
        Set<LocalDate> days = new HashSet<>(activeDays);
        int best = 0;
        for (LocalDate day : days) {
            if (days.contains(day.minusDays(1))) {
                continue;                              // not the start of a streak: it is counted from its start
            }
            int length = 1;
            while (days.contains(day.plusDays(length))) {
                length++;
            }
            best = Math.max(best, length);
        }
        return best;                                   // each day is visited at most twice overall: O(n)
    }
}
