package module01.p05_polymorphism;

import java.math.BigDecimal;

/**
 * Sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً): the compiler knows every subtype, enabling exhaustive (شمولية: تغطية كل الحالات الممكنة) switches.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 * </ul>
 */
public sealed interface PaymentMethod permits Card, BankAccount, Wallet {
    BigDecimal fee(BigDecimal amount);

    String describe();
}
