package module04.p13_comparators;

import java.math.BigDecimal;
import java.util.Comparator;

/**
 * Lesson 4 (intermediate): sorting by several keys, and where {@code reversed()} goes.
 *
 * <p>{@code a.thenComparing(b)} means "use {@code a}; only when {@code a} says the two are tied, ask {@code b}".
 * A merchant (التاجر) statement sorted "merchant A→Z, then biggest amount first, then id" is a chain of three keys.
 *
 * <p><b>The trap:</b> {@code reversed()} reverses EVERYTHING to its left. {@code comparing(merchant)
 * .thenComparing(amount).reversed()} sorts merchants Z→A too. To reverse one key, give that key its own order:
 * {@code thenComparing(Payment::amount, Comparator.reverseOrder())}.
 *
 * <p><b>Compile-time trap:</b> {@code Comparator.comparing(p -> p.merchant()).reversed()} does not compile: the
 * lambda's parameter type can't be inferred through a method chain, so {@code p} is {@code Object}. Use a method
 * reference ({@code Payment::merchant}), a typed lambda ({@code (Payment p) -> p.merchant()}), or a type witness
 * ({@code Comparator.<Payment, String>comparing(...)}).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code thenComparing(keyExtractor)}/{@code thenComparing(key, keyOrder)}: tie-breakers, applied left to right.</li>
 *   <li>{@code thenComparingLong}: primitive tie-breaker.</li>
 *   <li>{@code reversed()}: reverses the whole comparator built so far.</li>
 *   <li>{@code Comparator.reverseOrder()}: natural order reversed, for one key.</li>
 * </ul>
 */
public final class C04MultiKeySorting {
    private C04MultiKeySorting() {
    }

    /** GOOD: merchant A→Z, biggest amount first within a merchant, then id for a fully deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) order. */
    public static final Comparator<Payment> STATEMENT_ORDER = Comparator
            .comparing(Payment::merchant)
            .thenComparing(Payment::amount, Comparator.reverseOrder())
            .thenComparingLong(Payment::id);

    /** BAD: meant "amount descending", but reversed() also flips the merchant order to Z→A. */
    public static final Comparator<Payment> REVERSED_TOO_MUCH = Comparator
            .comparing(Payment::merchant)
            .thenComparing(Payment::amount)
            .reversed();

    /** The three ways to make a lambda key compile inside a chain. All equal to merchant Z→A. */
    public static final Comparator<Payment> MERCHANT_DESC_METHOD_REF = Comparator.comparing(Payment::merchant).reversed();
    public static final Comparator<Payment> MERCHANT_DESC_TYPED_LAMBDA =
            Comparator.comparing((Payment p) -> p.merchant()).reversed();
    public static final Comparator<Payment> MERCHANT_DESC_TYPE_WITNESS =
            Comparator.<Payment, String>comparing(p -> p.merchant()).reversed();

    /** Same chain written by hand, to show what thenComparing does for you. */
    public static int statementOrderByHand(Payment a, Payment b) {
        int byMerchant = a.merchant().compareTo(b.merchant());
        if (byMerchant != 0) {
            return byMerchant;
        }
        BigDecimal amountA = a.amount();
        int byAmountDesc = b.amount().compareTo(amountA);   // b before a: descending
        if (byAmountDesc != 0) {
            return byAmountDesc;
        }
        return Long.compare(a.id(), b.id());
    }
}
