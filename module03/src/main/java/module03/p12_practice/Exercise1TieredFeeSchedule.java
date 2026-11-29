package module03.p12_practice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Exercise 1 (TreeMap / NavigableMap) - tiered FX fee schedule. Reference solution.
 *
 * <p>Fee percentage depends on the amount band: [0, 1000) 1.0%, [1000, 10000) 0.5%, [10000, +inf) 0.25%. Lookup is
 * {@code floorEntry(amount)}: O(log n) and no if-else ladder. The schedule must start at zero (no gap below the first
 * tier) and must not contain duplicate thresholds (حد يُطلق إجراءً عند تجاوزه). A minimum fee applies.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code floorEntry(amount)}: the tier whose lower bound is the greatest &lt;= amount.</li>
 *   <li>{@code Collections.unmodifiableNavigableMap(map)}: read-only view that keeps the navigation methods.</li>
 * </ul>
 */
public final class Exercise1TieredFeeSchedule {
    private final NavigableMap<BigDecimal, BigDecimal> percentByLowerBound;
    private final BigDecimal minimumFee;

    public Exercise1TieredFeeSchedule(Map<BigDecimal, BigDecimal> tiers, BigDecimal minimumFee) {
        Objects.requireNonNull(tiers);
        this.minimumFee = Objects.requireNonNull(minimumFee);
        TreeMap<BigDecimal, BigDecimal> sorted = new TreeMap<>(); // TreeMap uses compareTo: 1000 and 1000.00 collide
        for (var e : tiers.entrySet()) {
            if (e.getKey().signum() < 0 || e.getValue().signum() < 0) throw new IllegalArgumentException("negative tier");
            if (sorted.put(e.getKey(), e.getValue()) != null) throw new IllegalArgumentException("duplicate threshold " + e.getKey());
        }
        if (sorted.isEmpty() || sorted.firstKey().signum() != 0) throw new IllegalArgumentException("first tier must start at 0");
        this.percentByLowerBound = java.util.Collections.unmodifiableNavigableMap(sorted);
    }

    public BigDecimal percentFor(BigDecimal amount) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        return percentByLowerBound.floorEntry(amount).getValue();
    }

    public BigDecimal feeFor(BigDecimal amount) {
        BigDecimal fee = amount.multiply(percentFor(amount)).movePointLeft(2).setScale(2, RoundingMode.HALF_EVEN);
        return fee.max(minimumFee);
    }

    /** Amount at which the next (cheaper) tier starts, if any: useful for "send 3 EUR more to save fees" hints. */
    public java.util.Optional<BigDecimal> nextThreshold(BigDecimal amount) {
        return java.util.Optional.ofNullable(percentByLowerBound.higherKey(amount));
    }
}
