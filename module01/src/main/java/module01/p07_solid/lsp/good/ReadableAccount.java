package module01.p07_solid.lsp.good;

import java.math.BigDecimal;

/**
 * Read-only view of an account: every account can report its balance. Withdrawing is a separate capability
 * ({@link WithdrawableAccount}), so a fixed-deposit account never has to throw from {@code withdraw}, which keeps
 * Liskov substitution (مبدأ ليسكوف: يجب أن يعمل النوع الفرعي في أي مكان يُتوقع فيه النوع الأب).
 */
public interface ReadableAccount {
    BigDecimal balance();
}
