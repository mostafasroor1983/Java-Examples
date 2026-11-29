package module18.ch04;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Item 17 - Minimize mutability.
 *
 * <p>Immutable (غير قابل للتغيير بعد الإنشاء) classes are simple (one state forever), thread-safe (آمن عند الاستخدام من عدة خيوط معاً) without synchronisation, freely shareable and
 * cacheable, and make great map keys. Recipe: no mutators, final class, private final fields, defensive copies (نسخة دفاعية تمنع التعديل من الخارج) of
 * mutable (قابل للتغيير بعد الإنشاء) components, and "wither" methods that return new instances. Common values can be cached as constants.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code Objects.hash(...)}: easy {@code hashCode}; allocates an array on every call.</li>
 * </ul>
 */
public final class Item17Immutability {
    private Item17Immutability() {
    }

    /** Annual interest rate (سعر الفائدة) in percent, e.g. 3.25. */
    public static final class InterestRate {
        public static final InterestRate ZERO = new InterestRate(BigDecimal.ZERO);
        private final BigDecimal percent;

        private InterestRate(BigDecimal percent) {
            this.percent = percent.setScale(4, RoundingMode.HALF_EVEN);
        }

        public static InterestRate ofPercent(String percent) {
            BigDecimal p = new BigDecimal(percent);
            if (p.signum() == 0) return ZERO;
            if (p.compareTo(new BigDecimal("-10")) < 0 || p.compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("rate out of range");
            }
            return new InterestRate(p);
        }

        /** Returns a NEW instance; this one never changes. */
        public InterestRate plusBasisPoints(int bps) {
            return new InterestRate(percent.add(BigDecimal.valueOf(bps, 2)));
        }

        /** Simple daily interest on a balance (ACT/365). */
        public BigDecimal dailyInterest(BigDecimal balance) {
            return balance.multiply(percent).divide(BigDecimal.valueOf(36_500), 2, RoundingMode.HALF_EVEN);
        }

        public BigDecimal percent() {
            return percent;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof InterestRate r && percent.equals(r.percent);
        }

        @Override
        public int hashCode() {
            return Objects.hash(percent);
        }
    }
}
