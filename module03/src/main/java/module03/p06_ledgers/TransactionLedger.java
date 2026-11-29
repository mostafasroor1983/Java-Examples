package module03.p06_ledgers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

/**
 * Practical ledger (دفتر الأستاذ: السجل المحاسبي للقيود) combining the collections: an append-only (إلحاق فقط: لا تعديل ولا حذف) ArrayList of entries,
 * a HashMap index by account, and a TreeMap index by timestamp for range queries.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code computeIfAbsent(k, x -> new ArrayList<>()).add(e)}: multimap idiom.</li>
 *   <li>{@code merge(k, amount, BigDecimal::add)}: running total per key.</li>
 *   <li>{@code getOrDefault(k, BigDecimal.ZERO)}: default for unknown keys.</li>
 *   <li>{@code subMap(from, true, to, false)}: time range view [from, to).</li>
 *   <li>{@code Collections.unmodifiableList(list)}: a read-only view; it still shows later changes to the list.</li>
 * </ul>
 */
public final class TransactionLedger {
    public record Entry(String id, String accountId, BigDecimal amount, Instant at) {
        public Entry {
            Objects.requireNonNull(id);
            Objects.requireNonNull(accountId);
            Objects.requireNonNull(amount);
            Objects.requireNonNull(at);
            if (amount.signum() == 0) throw new IllegalArgumentException("zero amount entry is meaningless");
        }
    }


    // In the real system, each one of these collection will be like a table in the
    // relational db to guraantee strong consistency.
    private final List<Entry> journal = new ArrayList<>();
    private final Map<String, List<Entry>> entriesByAccount = new HashMap<>();
    private final NavigableMap<Instant, List<Entry>> entriesByTime = new TreeMap<>();
    private final Map<String, BigDecimal> balancesByAccount = new HashMap<>();

    public void append(Entry e) {
        journal.add(e);
        entriesByAccount.computeIfAbsent(e.accountId(), k -> new ArrayList<>()).add(e);
        entriesByTime.computeIfAbsent(e.at(), k -> new ArrayList<>()).add(e);
        balancesByAccount.merge(e.accountId(), e.amount(), BigDecimal::add);
    }

    public BigDecimal balance(String accountId) {
        return balancesByAccount.getOrDefault(accountId, BigDecimal.ZERO);
    }

    public List<Entry> forAccount(String accountId) {
        return Collections.unmodifiableList(entriesByAccount.getOrDefault(accountId, List.of()));
    }

    public List<Entry> between(Instant fromInclusive, Instant toExclusive) {
        List<Entry> out = new ArrayList<>();
        entriesByTime.subMap(fromInclusive, true, toExclusive, false)
                .values() // list of entries for each
                .forEach(out::addAll);
        return out;
    }

    public int size() {
        return journal.size();
    }

    /**
     * Invariant (ثابت يجب أن يبقى صحيحاً دائماً) check used in tests: sum of journal == sum of balances.
     */
    public boolean balancesReconcileOld() {
        BigDecimal fromJournal = journal.stream()
                .map(Entry::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal fromBalances = balancesByAccount.values()
                .stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return fromJournal.compareTo(fromBalances) == 0;
    }


    public boolean balancesReconcile() {
        Optional<BigDecimal> journalBlance = journal.stream()
                .map(Entry::amount)
                .reduce(BigDecimal::add);
        Optional<BigDecimal> balances = balancesByAccount.values()
                .stream()
                .reduce(BigDecimal::add);
        return journalBlance.equals(balances);
    }
}
