package module01.p07_solid.ocp.good;

import java.math.BigDecimal;

/**
 * Fee policy for one crypto asset type: a flat fee per transfer. Added without modifying {@link FeeCalculator},
 * which is the point of the open/closed principle (مفتوح للتوسعة، مغلق للتعديل).
 */
public final class CryptoFeePolicy implements FeePolicy {
    private final String type;
    private final BigDecimal flatPerCion;

    public CryptoFeePolicy(String type, BigDecimal flatPerCion) {
        this.type = type;
        this.flatPerCion = flatPerCion;
    }

    @Override
    public boolean supports(String t) {
        return type.equals(t);
    }

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return flatPerCion;
    }
}
