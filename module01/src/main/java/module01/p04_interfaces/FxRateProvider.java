package module01.p04_interfaces;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Interface = contract (عقد: ما تضمنه الدالة للمستدعي). Default methods give behaviour that is derived from the abstract ones,
 * static methods give factories; implementations stay tiny.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code orElseThrow()}: the value, or {@code NoSuchElementException} (or your exception) if empty.</li>
 * </ul>
 */
public interface FxRateProvider {

    Optional<BigDecimal> rate(String base, String quote);

    default BigDecimal rateOrThrow(String base, String quote) {
        return rate(base, quote).orElseThrow(() ->
                new IllegalArgumentException("no rate for " + base + "/" + quote));
    }

    default Optional<BigDecimal> inverseRate(String base, String quote) {
        return rate(quote, base).map(r -> BigDecimal.ONE.divide(r, 10, java.math.RoundingMode.HALF_EVEN));
    }

    /** Try this provider first, then the fallback (بديل احتياطي عند الفشل). */
    default FxRateProvider orElse(FxRateProvider fallback) {
        FxRateProvider primary = this;
        return (base, quote) -> primary.rate(base, quote).or(() -> fallback.rate(base, quote));
    }

    static FxRateProvider fixed(String base, String quote, BigDecimal value) {
        return (b, q) -> b.equals(base) && q.equals(quote) ? Optional.of(value) : Optional.empty();
    }
}
