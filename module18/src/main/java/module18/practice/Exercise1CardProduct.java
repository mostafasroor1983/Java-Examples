package module18.practice;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Exercise 1 (items 1, 2, 10, 11, 12, 14, 17) - immutable (غير قابل للتغيير بعد الإنشاء) card product catalogue entry. Reference solution.
 *
 * <ul>
 *   <li>Item 2: builder for the many optional attributes, validating cross-field rules in {@code build()}.</li>
 *   <li>Item 1: named static factory (دالة إنشاء ثابتة بدل المنشئ) {@code standardDebit(code)} for the common case.</li>
 *   <li>Item 17: final class, private final fields, defensive copy (نسخة دفاعية تمنع التعديل من الخارج) of the feature set.</li>
 *   <li>Items 10/11: equality by product code (the business key), hashCode consistent with it.</li>
 *   <li>Item 14: natural order by tier, then monthly fee, then code, built with Comparator combinators.</li>
 *   <li>Item 12: informative toString.</li>
 * </ul>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code toPlainString()}: the number without scientific notation ({@code 1000}, not {@code 1E+3}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code EnumMap}/{@code EnumSet}: compact, fast collections for enum keys.</li>
 *   <li>{@code Comparator.comparing(key).thenComparing(...)}: build a comparator from key extractors.</li>
 * </ul>
 */
public final class Exercise1CardProduct implements Comparable<Exercise1CardProduct> {
    public enum Tier { STANDARD, PLUS, PREMIUM, METAL }

    public enum Feature { CONTACTLESS, VIRTUAL_CARDS, LOUNGE_ACCESS, TRAVEL_INSURANCE, CASHBACK }

    private static final Comparator<Exercise1CardProduct> ORDER = Comparator.comparing((Exercise1CardProduct p) -> p.tier)
            .thenComparing(p -> p.monthlyFee).thenComparing(p -> p.code);

    private final String code;
    private final Tier tier;
    private final BigDecimal monthlyFee;
    private final BigDecimal atmFreeMonthly;
    private final Set<Feature> features;

    private Exercise1CardProduct(Builder b) {
        this.code = b.code;
        this.tier = b.tier;
        this.monthlyFee = b.monthlyFee;
        this.atmFreeMonthly = b.atmFreeMonthly;
        this.features = b.features.isEmpty() ? Set.of() : Set.copyOf(b.features); // immutable copy
    }

    public static Builder builder(String code, Tier tier) {
        return new Builder(code, tier);
    }

    /** Item 1: named factory for the default product. */
    public static Exercise1CardProduct standardDebit(String code) {
        return builder(code, Tier.STANDARD).feature(Feature.CONTACTLESS).build();
    }

    public static final class Builder {
        private final String code;
        private final Tier tier;
        private BigDecimal monthlyFee = BigDecimal.ZERO.setScale(2);
        private BigDecimal atmFreeMonthly = new BigDecimal("200.00");
        private final EnumSet<Feature> features = EnumSet.noneOf(Feature.class);

        private Builder(String code, Tier tier) {
            this.code = Objects.requireNonNull(code);
            this.tier = Objects.requireNonNull(tier);
            if (!code.matches("[A-Z0-9_]{3,20}")) throw new IllegalArgumentException("invalid product code");
        }

        public Builder monthlyFee(String fee) {
            this.monthlyFee = new BigDecimal(fee).setScale(2, java.math.RoundingMode.UNNECESSARY);
            return this;
        }

        public Builder atmFreeMonthly(String amount) {
            this.atmFreeMonthly = new BigDecimal(amount).setScale(2, java.math.RoundingMode.UNNECESSARY);
            return this;
        }

        public Builder feature(Feature f) {
            features.add(Objects.requireNonNull(f));
            return this;
        }

        public Exercise1CardProduct build() {
            if (monthlyFee.signum() < 0 || atmFreeMonthly.signum() < 0) throw new IllegalArgumentException("amounts must be >= 0");
            if (tier == Tier.STANDARD && monthlyFee.signum() > 0) throw new IllegalArgumentException("STANDARD must be free");
            if (features.contains(Feature.LOUNGE_ACCESS) && tier.compareTo(Tier.PREMIUM) < 0) {
                throw new IllegalArgumentException("lounge access requires PREMIUM or above");
            }
            return new Exercise1CardProduct(this);
        }
    }

    public String code() { return code; }

    public Tier tier() { return tier; }

    public BigDecimal monthlyFee() { return monthlyFee; }

    public Set<Feature> features() { return features; }

    public boolean has(Feature f) { return features.contains(f); }

    @Override
    public boolean equals(Object o) {
        return o instanceof Exercise1CardProduct p && code.equals(p.code); // business key
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }

    @Override
    public int compareTo(Exercise1CardProduct o) {
        return ORDER.compare(this, o);
    }

    @Override
    public String toString() {
        return "CardProduct[" + code + ", " + tier + ", fee=" + monthlyFee.toPlainString() + "/month, features=" + new java.util.TreeSet<>(features) + "]";
    }
}
