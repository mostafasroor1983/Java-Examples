package module01.p03_abstraction;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicLong;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */

public final class CardPaymentProcessor extends PaymentProcessor {
    private final AtomicLong sequence = new AtomicLong();

    @Override
    protected String settle(BigDecimal amount, String currency) {
        return "CARD-" + sequence.incrementAndGet();
    }

    @Override
    protected String rail() {
        return "CARD";
    }
}
