package com.revolut.buildit.p04_shoppingcart;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Shared tiny money helper for Build It modules that only need one currency.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 * </ul>
 */
public final class Money {
    private Money() {
    }

    public static BigDecimal of(String v) {
        return new BigDecimal(v).setScale(2, RoundingMode.HALF_EVEN);
    }

    public static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_EVEN);
    }
}
