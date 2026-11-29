package module18.ch04;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Item 23 - Prefer class hierarchies to tagged classes.
 *
 * <p>A "tagged class" has a kind field plus fields for every kind, most unused, and a switch in every method. It is
 * verbose, error-prone (forget a case, read the wrong field) and memory-wasteful. Java 17 sealed interfaces (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) + records
 * give each variant exactly its own fields, and Java 21 pattern-matching switch makes handling exhaustive (شمولية: تغطية كل الحالات الممكنة).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive.</li>
 *   <li>Record pattern (نمط السجل: فحص النوع وتفكيك الحقول معاً) (Java 21): {@code case Type(var a, var b) ->} checks the type and unpacks the record in one step.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code movePointLeft(n)}: shifts the decimal point, e.g. 1234 minor units (أصغر وحدة للعملة مثل السنت) to 12.34.</li>
 * </ul>
 */
public final class Item23ClassHierarchies {
    private Item23ClassHierarchies() {
    }

    /** BAD: tagged class. */
    public static final class TaggedFee {
        public enum Kind { FLAT, PERCENTAGE, TIERED }

        final Kind kind;
        BigDecimal flat;        // FLAT only
        BigDecimal percent;     // PERCENTAGE only
        BigDecimal threshold;   // TIERED only
        BigDecimal low, high;   // TIERED only

        public TaggedFee(Kind kind, BigDecimal a, BigDecimal b, BigDecimal c) {
            this.kind = kind;
            switch (kind) {
                case FLAT -> flat = a;
                case PERCENTAGE -> percent = a;
                case TIERED -> { threshold = a; low = b; high = c; }
            }
        }

        public BigDecimal feeFor(BigDecimal amount) {
            return switch (kind) {
                case FLAT -> flat;
                case PERCENTAGE -> amount.multiply(percent).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
                case TIERED -> amount.compareTo(threshold) <= 0 ? low : high;
            };
        }
    }

    /** GOOD: sealed hierarchy (17) + exhaustive pattern switch (21). */
    public sealed interface Fee permits Flat, Percentage, Tiered { }

    public record Flat(BigDecimal amount) implements Fee { }

    public record Percentage(BigDecimal percent) implements Fee { }

    public record Tiered(BigDecimal threshold, BigDecimal low, BigDecimal high) implements Fee { }

    public static BigDecimal feeFor(Fee fee, BigDecimal amount) {
        return switch (fee) {
            case Flat(var f) -> f;
            case Percentage(var p) -> amount.multiply(p).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
            case Tiered(var t, var low, var high) -> amount.compareTo(t) <= 0 ? low : high;
        };
    }
}
