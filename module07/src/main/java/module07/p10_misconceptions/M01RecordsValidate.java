package module07.p10_misconceptions;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Misconception 1: "A record is a safe value type out of the box."
 *
 * <p><b>Why it fails:</b> a record generates a constructor that accepts ANY values, including {@code null},
 * negative amounts and lowercase currency codes. Invalid values then travel through the system and fail far
 * away (or not at all).
 *
 * <p><b>Fix:</b> a compact constructor that validates and normalises; it runs before the fields are assigned.
 *
 * <p><b>Takeaway:</b> records remove boilerplate (شيفرة متكررة لا تضيف منطقاً), not the need for invariants (ثابت يجب أن يبقى صحيحاً دائماً).
 */
public final class M01RecordsValidate {
    private M01RecordsValidate() {
    }

    /** BAD: anything goes. */
    public record BadMoney(BigDecimal amount, String currency) {
    }

    /** GOOD: valid by construction. */
    public record GoodMoney(BigDecimal amount, String currency) {
        public GoodMoney {
            Objects.requireNonNull(amount, "amount");
            Objects.requireNonNull(currency, "currency");
            if (amount.signum() < 0) {
                throw new IllegalArgumentException("amount must not be negative");
            }
            if (!currency.matches("[A-Z]{3}")) {
                throw new IllegalArgumentException("currency must be an ISO code like EUR");
            }
            amount = amount.setScale(2, java.math.RoundingMode.HALF_EVEN);
        }
    }
}
