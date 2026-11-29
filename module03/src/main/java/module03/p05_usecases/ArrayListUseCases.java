package module03.p05_usecases;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * {@link ArrayList}: indexed access and fast iteration over an ordered sequence.
 *
 * <ol>
 *   <li><b>Paging a statement</b>: O(1) {@code get(i)} / {@code subList} make "page 3 of 20 rows" trivial.</li>
 *   <li><b>Collect, filter, iterate</b>: build the day's transactions in order and drop declined ones with
 *   {@code removeIf} (never {@code remove} inside a for-each loop).</li>
 *   <li><b>Advanced - binary search on a sorted list</b>: find the first transaction at or after a timestamp in
 *   O(log n) with {@code Collections.binarySearch} and its insertion point.</li>
 *   <li><b>Advanced - merge two sorted lists</b>: combine two time-ordered feeds in O(n + m) with two indexes
 *   into a pre-sized list, instead of concatenating and re-sorting in O((n + m) log(n + m)).</li>
 * </ol>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code subList(from, to)}: a view of the original list, not a copy; copy it before returning it.</li>
 *   <li>{@code List.copyOf(...)}: immutable (غير قابل للتغيير بعد الإنشاء) copy (rejects nulls).</li>
 *   <li>{@code Collections.binarySearch(list, key, cmp)}: index if found, else {@code -(insertionPoint) - 1}; the list must be sorted by the same comparator.</li>
 *   <li>{@code removeIf(predicate)}: removes matches in one pass.</li>
 * </ul>
 */
public final class ArrayListUseCases {
    private ArrayListUseCases() {
    }

    public record Transaction(String id, BigDecimal amount, boolean declined) {
    }

    public record TimedTransaction(String id, long epochMillis) {
    }

    /**
     * Use case 1: return page {@code page} (0-based) of a statement with {@code size} rows per page.
     * Returns an empty list past the end.
     */
    public static List<Transaction> statementPage(List<Transaction> statement, int page, int size) {
        if (page < 0 || size <= 0) {
            throw new IllegalArgumentException("page must be >= 0 and size > 0");
        }
        int from = page * size;
        if (from >= statement.size()) {
            return List.of();
        }
        int to = Math.min(from + size, statement.size());
        return List.copyOf(statement.subList(from, to)); // copy: subList is a view of the original
    }

    /** Use case 2: keep only settled (non-declined) transactions, preserving their original order, and total them. */
    public static BigDecimal settledTotal(List<Transaction> dayTransactions) {
        List<Transaction> settled = new ArrayList<>(dayTransactions); // copy: don't mutate the caller's list
        settled.removeIf(Transaction::declined);
        BigDecimal total = BigDecimal.ZERO;
        for (Transaction t : settled) {
            total = total.add(t.amount());
        }
        return total;
    }

    /**
     * Use case 3: all transactions from {@code fromMillis} onwards. {@code sortedByTime} must be sorted by time.
     *
     * <p>{@code binarySearch} returns the index if found, otherwise {@code -(insertionPoint) - 1}. With duplicate
     * timestamps it may land on any of them, so we step back to the first one.
     */
    public static List<TimedTransaction> since(List<TimedTransaction> sortedByTime, long fromMillis) {
        Comparator<TimedTransaction> byTime = Comparator.comparingLong(TimedTransaction::epochMillis);
        int i = Collections.binarySearch(sortedByTime, new TimedTransaction("probe", fromMillis), byTime);
        int start = i >= 0 ? i : -i - 1;
        while (start > 0 && sortedByTime.get(start - 1).epochMillis() == fromMillis) {
            start--;                                   // first of equal timestamps
        }
        return List.copyOf(sortedByTime.subList(start, sortedByTime.size()));
    }

    /** Use case 4: merge two time-sorted feeds into one time-sorted list (stable: ties keep feed A first). */
    public static List<TimedTransaction> mergeSorted(List<TimedTransaction> a, List<TimedTransaction> b) {
        List<TimedTransaction> merged = new ArrayList<>(a.size() + b.size()); // pre-size: no internal resizes
        int i = 0;
        int j = 0;
        while (i < a.size() && j < b.size()) {
            merged.add(a.get(i).epochMillis() <= b.get(j).epochMillis() ? a.get(i++) : b.get(j++));
        }
        while (i < a.size()) {
            merged.add(a.get(i++));
        }
        while (j < b.size()) {
            merged.add(b.get(j++));
        }
        return merged;
    }
}
