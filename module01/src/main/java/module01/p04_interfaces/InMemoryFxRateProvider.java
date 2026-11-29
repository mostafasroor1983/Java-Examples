package module01.p04_interfaces;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 * </ul>
 */

public final class InMemoryFxRateProvider implements FxRateProvider {
    private final Map<String, BigDecimal> rates;

    public InMemoryFxRateProvider(Map<String, BigDecimal> rates) {
        this.rates = Map.copyOf(rates);
    }

    @Override
    public Optional<BigDecimal> rate(String base, String quote) {
        return Optional.ofNullable(rates.get(base + "/" + quote));
    }
}
