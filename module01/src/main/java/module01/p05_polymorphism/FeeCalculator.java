package module01.p05_polymorphism;

import java.math.BigDecimal;

/**
 * Two flavours of polymorphism (تعدد الأشكال: الاستدعاء نفسه بسلوك مختلف حسب النوع): subtype dispatch (method.fee) and
 * pattern matching over a sealed type (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) (exhaustive (شمولية: تغطية كل الحالات الممكنة) switch, no default).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 * </ul>
 */
public final class FeeCalculator {
    private FeeCalculator() {
    }

    /** Runtime dispatch - the classic OOP way. */
    public static BigDecimal feeViaDispatch(PaymentMethod method, BigDecimal amount) {
        return method.fee(amount);
    }

    /** Pattern matching - useful when behaviour belongs to the use case, not the type. */
    public static String riskBand(PaymentMethod method, BigDecimal amount) {
        return switch (method) {
            case Card c when amount.compareTo(new BigDecimal("1000")) > 0 -> "HIGH";
            case Card c -> "MEDIUM";
            case BankAccount b -> "LOW";
            case Wallet w -> "LOW";
        };
    }
}
