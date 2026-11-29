package module06.p08_exercise1;

import module06.p01_basics.Transaction;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Exercise 1: risk report. For each account: number of debits (قيد خصم من الحساب), largest debit, total debit volume;
 * flag accounts whose debit volume exceeds a threshold (حد يُطلق إجراءً عند تجاوزه), sorted by volume desc.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Sequenced collections (Java 21): {@code getFirst()}, {@code getLast()}, {@code reversed()} on lists, deques and linked maps.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 *   <li>{@code reversed()} flips the whole comparator chain so far; {@code reverseOrder()} gives descending natural order.</li>
 *   <li>{@code Collectors.groupingBy(key, downstream)}: group into a map; pass a map factory if you need an order.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 * </ul>
 */
public final class RiskReport {
    public record AccountRisk(String accountId, long debitCount, BigDecimal largestDebit, BigDecimal debitVolume, boolean flagged) {
    }

    private RiskReport() {
    }

    public static List<AccountRisk> build(List<Transaction> txs, BigDecimal flagThreshold) {
        Map<String, List<Transaction>> byAccount = txs.stream()
                .filter(Transaction::isDebit)
                .collect(Collectors.groupingBy(Transaction::accountId));

        return byAccount.entrySet().stream()
                .map(e -> {
                    List<Transaction> debits = e.getValue();
                    BigDecimal volume = debits.stream().map(t -> t.amount().abs()).reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal largest = debits.stream().map(t -> t.amount().abs()).max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
                    return new AccountRisk(e.getKey(), debits.size(), largest, volume, volume.compareTo(flagThreshold) > 0);
                })
                .sorted(Comparator.comparing(AccountRisk::debitVolume).reversed().thenComparing(AccountRisk::accountId))
                .collect(Collectors.toList());
    }

    public static List<String> flaggedAccounts(List<Transaction> txs, BigDecimal threshold) {
        return build(txs, threshold).stream().filter(AccountRisk::flagged).map(AccountRisk::accountId).collect(Collectors.toList());
    }
}
