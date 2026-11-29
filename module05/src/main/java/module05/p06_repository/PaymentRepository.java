package module05.p06_repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * Specialisation adds domain queries on top of the generic base; nothing is duplicated.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 * </ul>
 */
public final class PaymentRepository extends InMemoryRepository<Payment, PaymentId> {

    public List<Payment> findByCustomer(String customerId) {
        return findWhere(p -> p.customerId().equals(customerId));
    }

    public BigDecimal settledTotal() {
        return findWhere(p -> p.status() == Payment.Status.SETTLED).stream()
                .map(Payment::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
