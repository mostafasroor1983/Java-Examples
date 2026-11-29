package module01.p07_solid.isp.bad;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * BAD (ISP violation): a refund-only integration forced to implement the whole fat {@link PaymentGateway} interface,
 * so four of its five methods throw {@code UnsupportedOperationException}. Callers cannot tell from the type which
 * methods are safe. See {@code isp.good} for role interfaces (واجهات أدوار صغيرة متخصصة).
 */
public class RefundOnlyGateway implements PaymentGateway {
    private final List<String> refunds = new ArrayList<>();

    @Override
    public String charge(String card, BigDecimal amount) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void refund(String reference, BigDecimal amount) {
        refunds.add(reference + ":" + amount);
    }

    @Override
    public void settleBatch() {
        throw new UnsupportedOperationException();
    }

    @Override
    public String generateMonthlyReport() {
        throw new UnsupportedOperationException();
    }

    @Override
    public void rotateApiKeys() {
        throw new UnsupportedOperationException();
    }

    public List<String> refunds() {
        return refunds;
    }
}
