package module01.p07_solid.srp.good;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */

public final class InMemoryPaymentRepository implements PaymentRepository {
    private final List<String> rows = new ArrayList<>();

    @Override
    public void save(String customerEmail, BigDecimal amount) {
        rows.add(customerEmail + ":" + amount);
    }

    public List<String> rows() {
        return List.copyOf(rows);
    }
}
