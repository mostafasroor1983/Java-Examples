package module05.p07_result;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shows Result in a pipeline: validate -> debit (قيد خصم من الحساب) -> credit, each step typed.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code flatMap}: map each element to a stream (or Optional) and flatten the results.</li>
 * </ul>
 */
public final class TransferService {
    public enum TransferError { INVALID_AMOUNT, UNKNOWN_ACCOUNT, INSUFFICIENT_FUNDS, SAME_ACCOUNT }

    public record Receipt(String from, String to, BigDecimal amount) {
    }

    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();

    public void open(String account, BigDecimal balance) {
        balances.put(account, balance);
    }

    public BigDecimal balance(String account) {
        return balances.getOrDefault(account, BigDecimal.ZERO);
    }

    public Result<Receipt, TransferError> transfer(String from, String to, BigDecimal amount) {
        return validate(from, to, amount)
                .flatMap(a -> debit(from, a))
                .map(a -> {
                    balances.merge(to, a, BigDecimal::add);
                    return new Receipt(from, to, a);
                });
    }

    private Result<BigDecimal, TransferError> validate(String from, String to, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) return Result.err(TransferError.INVALID_AMOUNT);
        if (from.equals(to)) return Result.err(TransferError.SAME_ACCOUNT);
        if (!balances.containsKey(from) || !balances.containsKey(to)) return Result.err(TransferError.UNKNOWN_ACCOUNT);
        return Result.ok(amount);
    }

    private synchronized Result<BigDecimal, TransferError> debit(String from, BigDecimal amount) {
        BigDecimal bal = balances.get(from);
        if (bal.compareTo(amount) < 0) return Result.err(TransferError.INSUFFICIENT_FUNDS);
        balances.put(from, bal.subtract(amount));
        return Result.ok(amount);
    }
}
