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

public final class RecordingNotifier implements Notifier {
    private final List<String> messages = new ArrayList<>();

    @Override
    public void paymentReceived(String customerEmail, BigDecimal amount) {
        messages.add(customerEmail + " <- " + amount);
    }

    public List<String> messages() {
        return List.copyOf(messages);
    }
}
