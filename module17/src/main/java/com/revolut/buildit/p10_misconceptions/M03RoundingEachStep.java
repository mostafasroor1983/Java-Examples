package com.revolut.buildit.p10_misconceptions;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Misconception 3: "Rounding after every step is harmless; it is only a cent."
 *
 * <p><b>Why it fails:</b> each rounding adds up to half a cent of error, and the errors compound across steps
 * (EUR→USD→GBP) and across millions of conversions. The customer is quoted one amount and charged another, and
 * reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) against the provider's totals breaks.
 *
 * <p><b>Fix:</b> compute with full precision (الدقة: عدد الأرقام المعنوية) (or a high {@code MathContext}) and round ONCE, at the end, to the
 * target currency's minor units (أصغر وحدة للعملة مثل السنت), with a documented rounding mode (طريقة التقريب).
 *
 * <p><b>Takeaway:</b> round at the boundary, not in the middle.
 */
public final class M03RoundingEachStep {
    private M03RoundingEachStep() {
    }

    /** BAD: rounds the intermediate USD amount. */
    public static BigDecimal badConvert(BigDecimal eur, BigDecimal eurUsd, BigDecimal usdGbp) {
        BigDecimal usd = eur.multiply(eurUsd).setScale(2, RoundingMode.HALF_EVEN);
        return usd.multiply(usdGbp).setScale(2, RoundingMode.HALF_EVEN);
    }

    /** GOOD: one rounding at the end. */
    public static BigDecimal goodConvert(BigDecimal eur, BigDecimal eurUsd, BigDecimal usdGbp) {
        return eur.multiply(eurUsd).multiply(usdGbp).setScale(2, RoundingMode.HALF_EVEN);
    }
}
