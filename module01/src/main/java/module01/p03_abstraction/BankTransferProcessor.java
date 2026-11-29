package module01.p03_abstraction;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicLong;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */

public final class BankTransferProcessor extends PaymentProcessor {
    private final AtomicLong sequence = new AtomicLong();

    @Override
    protected String settle(BigDecimal amount, String currency) {
        return "SEPA-" + sequence.incrementAndGet();
    }

    @Override
    protected String rail() {
        return "BANK_TRANSFER";
    }
}
