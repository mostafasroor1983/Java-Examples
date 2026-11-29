package module01.p05_polymorphism;

import java.math.BigDecimal;

/**
 * Bank-transfer payment method identified by IBAN (رقم الحساب المصرفي الدولي). Charges a flat 0.20 fee whatever the
 * amount; callers depend only on {@link PaymentMethod}, so adding a method never touches the fee calculator.
 */
public record BankAccount(String iban) implements PaymentMethod {
    private static final BigDecimal FLAT = new BigDecimal("0.20");

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return FLAT;
    }

    @Override
    public String describe() {
        return "bank account " + iban;
    }
}
