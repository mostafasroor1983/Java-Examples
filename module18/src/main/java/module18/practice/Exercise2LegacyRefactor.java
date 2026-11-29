package module18.practice;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Exercise 2 (items 17, 23, 34, 37, 61) - refactor a legacy transaction class. Reference solution.
 *
 * <p>{@link LegacyCardTxn} is the "before": mutable (قابل للتغيير بعد الإنشاء) public fields, int constants for the type (item 34), a tagged class
 * where most fields are unused depending on the type (item 23), a nullable boxed {@code Integer} (item 61), and an array
 * indexed by type for totals (item 37). The "after" is a sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) of immutable (غير قابل للتغيير بعد الإنشاء) records, an enum, an exhaustive (شمولية: تغطية كل الحالات الممكنة)
 * pattern switch (Java 21) and an {@link EnumMap}. Both compute the same net effect on the account, which the test proves.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 *   <li>Record pattern (نمط السجل: فحص النوع وتفكيك الحقول معاً) (Java 21): {@code case Type(var a, var b) ->} checks the type and unpacks the record in one step.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code EnumMap}/{@code EnumSet}: compact, fast collections for enum keys.</li>
 * </ul>
 */
public final class Exercise2LegacyRefactor {
    private Exercise2LegacyRefactor() {
    }

    // ---------------- BEFORE ----------------
    public static final class LegacyCardTxn {
        public static final int TYPE_PURCHASE = 0, TYPE_REFUND = 1, TYPE_ATM = 2;
        public int type;
        public BigDecimal amount;
        public String merchant;      // PURCHASE and REFUND (استرداد المبلغ للعميل) only
        public BigDecimal atmFee;    // ATM only
        public Integer originalTxn;  // REFUND only, nullable boxed
    }

    /** Net effect on the account: purchases and ATM withdrawals (plus fee) are negative, refunds positive. */
    public static BigDecimal legacyNet(List<LegacyCardTxn> txns) {
        BigDecimal net = BigDecimal.ZERO;
        for (LegacyCardTxn t : txns) {
            if (t.type == LegacyCardTxn.TYPE_PURCHASE) net = net.subtract(t.amount);
            else if (t.type == LegacyCardTxn.TYPE_REFUND) net = net.add(t.amount);
            else if (t.type == LegacyCardTxn.TYPE_ATM) net = net.subtract(t.amount).subtract(t.atmFee);
            // unknown type: silently ignored - a classic legacy bug
        }
        return net;
    }

    public static BigDecimal[] legacyTotalsByType(List<LegacyCardTxn> txns) {
        BigDecimal[] totals = {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO}; // indexed by int constant
        for (LegacyCardTxn t : txns) totals[t.type] = totals[t.type].add(t.amount);
        return totals;
    }

    // ---------------- AFTER ----------------
    public enum Kind { PURCHASE, REFUND, ATM }

    public sealed interface CardTxn permits Purchase, Refund, AtmWithdrawal {
        BigDecimal amount();

        Kind kind();
    }

    public record Purchase(BigDecimal amount, String merchant) implements CardTxn {
        public Kind kind() { return Kind.PURCHASE; }
    }

    public record Refund(BigDecimal amount, String merchant, long originalTxn) implements CardTxn {
        public Kind kind() { return Kind.REFUND; }
    }

    public record AtmWithdrawal(BigDecimal amount, BigDecimal fee) implements CardTxn {
        public Kind kind() { return Kind.ATM; }
    }

    public static BigDecimal net(List<CardTxn> txns) {
        BigDecimal net = BigDecimal.ZERO;
        for (CardTxn t : txns) {
            net = net.add(switch (t) { // exhaustive: a new kind of transaction will not compile until handled
                case Purchase(var amount, var merchant) -> amount.negate();
                case Refund(var amount, var merchant, var original) -> amount;
                case AtmWithdrawal(var amount, var fee) -> amount.add(fee).negate();
            });
        }
        return net;
    }

    public static Map<Kind, BigDecimal> totalsByKind(List<CardTxn> txns) {
        Map<Kind, BigDecimal> totals = new EnumMap<>(Kind.class);
        for (CardTxn t : txns) totals.merge(t.kind(), t.amount(), BigDecimal::add);
        return totals;
    }

    /** Migration adapter: converts legacy rows, failing loudly on inconsistent data instead of ignoring it. */
    public static CardTxn fromLegacy(LegacyCardTxn t) {
        return switch (t.type) {
            case LegacyCardTxn.TYPE_PURCHASE -> new Purchase(t.amount, t.merchant);
            case LegacyCardTxn.TYPE_REFUND -> {
                if (t.originalTxn == null) throw new IllegalArgumentException("refund without original transaction");
                yield new Refund(t.amount, t.merchant, t.originalTxn);
            }
            case LegacyCardTxn.TYPE_ATM -> new AtmWithdrawal(t.amount, t.atmFee);
            default -> throw new IllegalArgumentException("unknown legacy type " + t.type);
        };
    }
}
