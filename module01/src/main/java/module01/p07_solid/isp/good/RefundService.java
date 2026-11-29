package module01.p07_solid.isp.good;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * GOOD: implements only what it can honour.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class RefundService implements Refunder {
    private final List<String> refunds = new ArrayList<>();

    @Override
    public void refund(String reference, BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("refund must be positive");
        }
        refunds.add(reference + ":" + amount);
    }

    public List<String> refunds() {
        return List.copyOf(refunds);
    }
}
