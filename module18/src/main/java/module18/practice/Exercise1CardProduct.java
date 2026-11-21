package module18.practice;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Exercise 1 (items 1, 2, 10, 11, 12, 14, 17) - immutable card product catalogue entry. Reference solution.
 *
 * <ul>
 *   <li>Item 2: builder for the many optional attributes, validating cross-field rules in {@code build()}.</li>
 *   <li>Item 1: named static factory {@code standardDebit(code)} for the common case.</li>
 *   <li>Item 17: final class, private final fields, defensive copy of the feature set.</li>
 *   <li>Items 10/11: equality by product code (the business key), hashCode consistent with it.</li>
 *   <li>Item 14: natural order by tier, then monthly fee, then code, built with Comparator combinators.</li>
 *   <li>Item 12: informative toString.</li>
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
