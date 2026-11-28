package module01.p07_solid.srp.good;

import java.math.BigDecimal;

public interface PaymentRepository {
    void save(String customerEmail, BigDecimal amount);
}
