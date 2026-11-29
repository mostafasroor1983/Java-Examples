package module01.p07_solid.srp.good;

import java.math.BigDecimal;

/**
 * Port for storing received payments. {@code PaymentService} depends on this interface, not on a database.
 */
public interface PaymentRepository {
    void save(String customerEmail, BigDecimal amount);
}
