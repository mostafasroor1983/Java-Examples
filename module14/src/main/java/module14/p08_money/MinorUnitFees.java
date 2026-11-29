package module14.p08_money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Fee = amount x rate, rounded HALF_EVEN (تقريب المصرفيين: التعادل يذهب للرقم الزوجي) to the minor unit (أصغر وحدة للعملة مثل السنت), computed two ways.
 *
 * <ul>
 *   <li>{@link #feeBigDecimal}: clear, arbitrary precision (الدقة: عدد الأرقام المعنوية), allocates several objects per call.</li>
 *   <li>{@link #feeMinorUnits}: amount in cents ({@code long}) and rate in basis points (نقطة أساس = 0.01٪) ({@code int}, 1 bp = 0.01%).
 *   No allocation, and roughly an order of magnitude faster in hot loops (card authorisation (تفويض البطاقة: حجز المبلغ مؤقتاً قبل التحصيل), interest accrual (استحقاق الفائدة تدريجياً) over millions of
 *   accounts). The price is that you must handle overflow (تجاوز السعة الرقمية) ({@link Math#multiplyExact}) and rounding yourself.</li>
 * </ul>
 * Rule of thumb: BigDecimal everywhere by default. Minor units only on measured hot paths, behind a well-tested API,
 * and verified against the BigDecimal reference (see the property test).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding, ties go to the even digit (no upward bias).</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 *   <li>{@code Math.addExact} etc.: throws {@code ArithmeticException} on overflow instead of silently wrapping around.</li>
 * </ul>
 */
public final class MinorUnitFees {
    private MinorUnitFees() {
    }

    public static BigDecimal feeBigDecimal(BigDecimal amount, BigDecimal ratePercent) {
        return amount.multiply(ratePercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_EVEN);
    }

    /**
     * @param amountMinor amount in minor units (cents), may be negative (refund (استرداد المبلغ للعميل) fees)
     * @param rateBps     rate in basis points (e.g. 145 = 1.45%)
     * @return fee in minor units, HALF_EVEN rounded
     * @throws ArithmeticException on overflow instead of silently wrapping around
     */
    public static long feeMinorUnits(long amountMinor, int rateBps) {
        long scaled = Math.multiplyExact(amountMinor, (long) rateBps); // cents x bps = fee in 1/10_000 of a cent
        long q = scaled / 10_000;
        long r = scaled % 10_000;                                     // same sign as scaled
        long absR2 = Math.abs(r) * 2;
        if (absR2 > 10_000 || (absR2 == 10_000 && (q & 1) != 0)) {   // > half, or exactly half and q is odd
            q += Long.signum(scaled);
        }
        return q;
    }

    public static long sumFeesMinor(long[] amountsMinor, int rateBps) {
        long total = 0;
        for (long a : amountsMinor) total = Math.addExact(total, feeMinorUnits(a, rateBps));
        return total;
    }

    public static BigDecimal sumFeesBigDecimal(BigDecimal[] amounts, BigDecimal ratePercent) {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal a : amounts) total = total.add(feeBigDecimal(a, ratePercent));
        return total;
    }
}
