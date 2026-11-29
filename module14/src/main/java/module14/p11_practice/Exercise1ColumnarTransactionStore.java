package module14.p11_practice;

import java.time.LocalDate;
import java.util.Arrays;

/**
 * Exercise 1 (memory layout, allocation, cache-friendliness) - columnar in-memory transaction store. Reference solution.
 *
 * <p>Holding 10 million {@code Transaction(LocalDate, BigDecimal, String)} objects costs well over 100 bytes each (object
 * headers, references, BigDecimal internals) and scatters data across the heap (الكومة). A columnar layout stores each field in
 * a primitive array: {@code int} epoch-day, {@code long} amount in minor units (أصغر وحدة للعملة مثل السنت), {@code int} merchant (التاجر) id. That is 16 bytes
 * per row, contiguous memory, no per-row objects for the GC to trace, and range sums that stream through arrays.
 * Rows are appended in date order, so a date range is found with binary search.
 *
 * <p>Not thread-safe (آمن عند الاستخدام من عدة خيوط معاً) (single writer during a batch load, then read-only); not a database (no durability).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Math.addExact} etc.: throws {@code ArithmeticException} on overflow (تجاوز السعة الرقمية) instead of silently wrapping around.</li>
 *   <li>{@code Arrays.copyOf}/{@code clone()}: shallow copies (نسخ سطحي: الكائنات الداخلية مشتركة); the usual way to defensively copy arrays.</li>
 *   <li>Bit tricks: {@code >>>} is an unsigned shift; {@code Integer.bitCount}/{@code numberOfLeadingZeros} work on raw bits.</li>
 * </ul>
 */
public final class Exercise1ColumnarTransactionStore {
    private int[] epochDays;
    private long[] amountsMinor;
    private int[] merchantIds;
    private int size;

    public Exercise1ColumnarTransactionStore(int initialCapacity) {
        epochDays = new int[Math.max(1, initialCapacity)];
        amountsMinor = new long[epochDays.length];
        merchantIds = new int[epochDays.length];
    }

    public void append(LocalDate date, long amountMinor, int merchantId) {
        int day = Math.toIntExact(date.toEpochDay());
        if (size > 0 && day < epochDays[size - 1]) throw new IllegalArgumentException("rows must be appended in date order");
        if (size == epochDays.length) {
            int cap = epochDays.length * 2;
            epochDays = Arrays.copyOf(epochDays, cap);
            amountsMinor = Arrays.copyOf(amountsMinor, cap);
            merchantIds = Arrays.copyOf(merchantIds, cap);
        }
        epochDays[size] = day;
        amountsMinor[size] = amountMinor;
        merchantIds[size] = merchantId;
        size++;
    }

    /** Sum of amounts with date in [from, to], inclusive. O(log n + k), no allocation. */
    public long sumBetween(LocalDate from, LocalDate to) {
        int start = firstIndexOnOrAfter(Math.toIntExact(from.toEpochDay()));
        int endDay = Math.toIntExact(to.toEpochDay());
        long sum = 0;
        for (int i = start; i < size && epochDays[i] <= endDay; i++) sum = Math.addExact(sum, amountsMinor[i]);
        return sum;
    }

    public long sumForMerchant(int merchantId) {
        long sum = 0;
        for (int i = 0; i < size; i++) if (merchantIds[i] == merchantId) sum = Math.addExact(sum, amountsMinor[i]);
        return sum;
    }

    private int firstIndexOnOrAfter(int day) {
        int lo = 0, hi = size; // lower-bound binary search (Arrays.binarySearch does not guarantee the FIRST match)
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (epochDays[mid] < day) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    public int size() {
        return size;
    }

    /** Approximate bytes used by the three columns. */
    public long approxBytes() {
        return (long) epochDays.length * (4 + 8 + 4);
    }
}
