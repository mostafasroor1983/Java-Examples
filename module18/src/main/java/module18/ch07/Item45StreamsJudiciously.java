package module18.ch07;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Item 45 - Use streams judiciously.
 *
 * <p>Streams shine for uniform transformations, filtering, grouping and aggregation. Loops win when you need to
 * modify local variables, return early, throw checked exceptions (استثناء يُلزم المترجم بمعالجته), or access several stages' values at once. Overusing
 * streams produces unreadable pipelines. Pick whichever reads better, name lambda parameters well, extract helper
 * methods, and never use {@code char} streams for text processing. Both versions below produce identical results.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 *   <li>Downstream (الخدمة التالية التي نستدعيها) collectors ({@code counting}, {@code mapping}, {@code reducing}...): what to do with each group's values.</li>
 * </ul>
 */
public final class Item45StreamsJudiciously {
    private Item45StreamsJudiciously() {
    }

    public record CardTxn(String merchant, BigDecimal amount) { }

    /** Stream version: natural for grouping + summing. */
    public static Map<String, BigDecimal> spendByMerchant(List<CardTxn> txns) {
        return txns.stream().collect(Collectors.groupingBy(CardTxn::merchant, TreeMap::new,
                Collectors.reducing(BigDecimal.ZERO, CardTxn::amount, BigDecimal::add)));
    }

    /** Loop version: clearer when you need early exit plus state. */
    public static List<CardTxn> untilBudgetExceeded(List<CardTxn> txns, BigDecimal budget) {
        List<CardTxn> out = new ArrayList<>();
        BigDecimal spent = BigDecimal.ZERO;
        for (CardTxn t : txns) {
            spent = spent.add(t.amount());
            if (spent.compareTo(budget) > 0) break; // early exit + mutable (قابل للتغيير بعد الإنشاء) local: loop is the right tool
            out.add(t);
        }
        return out;
    }
}
