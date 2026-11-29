package module03.p07_history;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Daily closing balances keyed by value date (تاريخ القيمة: متى يُحتسب أثر القيد) in a {@link TreeMap}, answering "what was the balance on date X?"
 * for interest accrual (استحقاق الفائدة تدريجياً), statements and regulatory reporting (التقارير الإلزامية للجهات الرقابية).
 *
 * <p>{@code floorEntry(date)} returns the last closing balance on or before the date in O(log n): days without
 * activity simply inherit the previous balance, so we never store a row per calendar day.
 *
 * <p>Back-valued postings (قيد مُرحَّل بتاريخ قيمة سابق، يعيد احتساب كل الأرصدة بعده) (a correction booked today with an earlier value date) shift every later closing
 * balance; {@code tailMap(valueDate, true)} finds exactly the affected range. Not thread-safe (آمن عند الاستخدام من عدة خيوط معاً): in production the
 * source of truth is the ledger (دفتر الأستاذ: السجل المحاسبي للقيود) table, and this is a read model (نموذج قراءة مشتق من البيانات الأصلية) rebuilt from it.
 *
 * <h2>NavigableMap methods used here (all O(log n) to locate, keys kept sorted)</h2>
 * <table>
 *   <caption>Navigation methods, with examples on keys {Jan 1, Jan 5, Jan 9}</caption>
 *   <tr><th>Method</th><th>Returns</th><th>Example</th><th>Used for</th></tr>
 *   <tr><td>{@code floorEntry(k)}</td>
 *       <td>entry with the <b>greatest key &lt;= k</b>, or {@code null} if none</td>
 *       <td>{@code floorEntry(Jan 7)} = Jan 5; {@code floorEntry(Jan 5)} = Jan 5; {@code floorEntry(Dec 31)} = null</td>
 *       <td>{@link #balanceAsOf}: the last closing balance on or before a date</td></tr>
 *   <tr><td>{@code ceilingEntry(k)}</td>
 *       <td>entry with the <b>smallest key &gt;= k</b>, or {@code null} if none</td>
 *       <td>{@code ceilingEntry(Jan 7)} = Jan 9; {@code ceilingEntry(Jan 5)} = Jan 5; {@code ceilingEntry(Jan 10)} = null</td>
 *       <td>the mirror of floor, e.g. "first day with activity on or after X" (not needed by this class)</td></tr>
 *   <tr><td>{@code tailMap(k, inclusive)}</td>
 *       <td><b>view</b> of all entries with keys {@code >= k} ({@code > k} if not inclusive)</td>
 *       <td>{@code tailMap(Jan 5, true)} = {Jan 5, Jan 9}; {@code tailMap(Jan 5, false)} = {Jan 9}</td>
 *       <td>{@link #post}: back-valuation (قيد بتاريخ قيمة سابق يغيّر الأرصدة اللاحقة) updates the value date and every later day</td></tr>
 *   <tr><td>{@code subMap(from, fromIncl, to, toIncl)}</td>
 *       <td><b>view</b> of the entries with keys between {@code from} and {@code to}</td>
 *       <td>{@code subMap(Jan 2, true, Jan 9, true)} = {Jan 5, Jan 9}; with {@code toIncl=false} = {Jan 5}</td>
 *       <td>{@link #minimumBalance}: only the days inside the period</td></tr>
 * </table>
 *
 * <p>Notes: {@code tailMap} and {@code subMap} return live <em>views</em>, not copies: changing a value through
 * them (as {@code post} does with {@code setValue}) changes the map, and putting a key outside the view's range
 * throws {@code IllegalArgumentException}. The related {@code lowerEntry}/{@code higherEntry} are the strict
 * versions ({@code <} and {@code >}), and {@code headMap(k, inclusive)} is the mirror of {@code tailMap}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code computeIfAbsent(date, f)}: creates the day's row once, from the previous balance.</li>
 *   <li>{@code Map.Entry.setValue} on a {@code tailMap} entry: writes straight into the underlying map.</li>
 * </ul>
 */
public final class BalanceHistory {
    private final NavigableMap<LocalDate, BigDecimal> closingBalances = new TreeMap<>();

    public void post(LocalDate valueDate, BigDecimal amount) {
        Objects.requireNonNull(valueDate, "valueDate");
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() == 0) throw new IllegalArgumentException("zero posting");

        // create the day's row from the previous closing balance if this is the first posting (ترحيل: قيد يُسجَّل على حساب في الدفتر) that day
        closingBalances.computeIfAbsent(valueDate, d -> balanceAsOf(d.minusDays(1)));

        // apply the posting to that day "inclusive=true" AND every later day (back-valuation)
        // tailMap and subMap return live views, not copies:
        // changing a value through them (as post does with setValue) changes the map
        for (Map.Entry<LocalDate, BigDecimal> e : closingBalances.tailMap(valueDate, true).entrySet()) {
            e.setValue(e.getValue().add(amount));
        }
    }

    public BigDecimal balanceAsOf(LocalDate date) {
        Map.Entry<LocalDate, BigDecimal> e = closingBalances.floorEntry(date);
        return e == null ? BigDecimal.ZERO : e.getValue();
    }

    /**
     * Lowest end-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) balance in [from, to], e.g. to check a minimum-balance fee waiver (إعفاء من الرسوم عند تحقق شرط مثل حد أدنى للرصيد).
     */
    public BigDecimal minimumBalanceOld(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) throw new IllegalArgumentException("from after to");
        BigDecimal min = balanceAsOf(from); // the balance carried into the period counts
        for (BigDecimal b : closingBalances.subMap(from, true, to, true).values()) {
            if (b.compareTo(min) < 0) min = b;
        }
        return min;
    }

    public BigDecimal minimumBalance(LocalDate from, LocalDate to) {
        Optional<BigDecimal> minOpt = closingBalances.subMap(from, true, to, true)
                .values()
                .stream()
                .min(Comparator.naturalOrder());

        return minOpt.orElseThrow(() -> new IllegalArgumentException("Error"));
    }

    /**
     * Sum of daily balances over [from, to] inclusive: the "balance-days" figure used for average-balance interest.
     */
    public BigDecimal balanceDaysOld(LocalDate from, LocalDate to) {
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) total = total.add(balanceAsOf(d));
        return total;
    }

    public BigDecimal balanceDays(LocalDate from, LocalDate to) {
        if (from.isAfter(to))
            throw new IllegalArgumentException("Error in dates.");

        BigDecimal total = BigDecimal.ZERO;
        // remeber that LocalDate & BigDecimal are immutable (غير قابل للتغيير بعد الإنشاء) any change is creating a new instance
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            System.out.println("Day: " + d);
            total = total.add(this.balanceAsOf(d));
        }
        System.out.println("=======");
        return total;
    }

    public NavigableMap<LocalDate, BigDecimal> getClosingBalances() {
        return new TreeMap<>(closingBalances);
    }

    public int storedDays() {
        return closingBalances.size();
    }
}
