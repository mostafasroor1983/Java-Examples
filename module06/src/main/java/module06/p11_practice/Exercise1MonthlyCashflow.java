package module06.p11_practice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Exercise 1 (groupingBy + teeing + exact BigDecimal sums) - monthly cash-flow report. Reference solution.
 *
 * <p>For each month: total inflow (positive amounts), total outflow (absolute value of negative amounts) and net.
 * One pass per month group with {@code Collectors.teeing} (Java 12) feeding two filtered summing collectors; months
 * ordered chronologically via a {@link TreeMap} factory. Money is summed with {@code BigDecimal::add}, never double.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 *   <li>{@code Collectors.teeing} (Java 12): two collectors in one pass, then combine the results.</li>
 *   <li>Downstream (الخدمة التالية التي نستدعيها) collectors ({@code counting}, {@code mapping}, {@code reducing}...): what to do with each group's values.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 * </ul>
 */
public final class Exercise1MonthlyCashflow {
    private Exercise1MonthlyCashflow() {
    }

    public record Txn(LocalDate date, BigDecimal amount) { }

    public record Cashflow(BigDecimal inflow, BigDecimal outflow) {
        public BigDecimal net() {
            return inflow.subtract(outflow);
        }
    }

    public static Map<YearMonth, Cashflow> byMonth(List<Txn> txns) {
        return txns.stream().collect(Collectors.groupingBy(t -> YearMonth.from(t.date()), TreeMap::new,
                Collectors.teeing(
                        Collectors.filtering(t -> t.amount().signum() > 0,
                                Collectors.reducing(BigDecimal.ZERO, Txn::amount, BigDecimal::add)),
                        Collectors.filtering(t -> t.amount().signum() < 0,
                                Collectors.reducing(BigDecimal.ZERO, t -> t.amount().negate(), BigDecimal::add)),
                        Cashflow::new)));
    }

    /** Months whose net is negative, in order: input for an "you spent more than you earned" nudge. */
    public static List<YearMonth> negativeMonths(List<Txn> txns) {
        return byMonth(txns).entrySet().stream().filter(e -> e.getValue().net().signum() < 0).map(Map.Entry::getKey).toList();
    }
}
