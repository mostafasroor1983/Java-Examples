package module01.p07_solid.isp.good;

import java.math.BigDecimal;

/**
 * Role interface for refunds (استرداد المبلغ للعميل). A refund-only provider implements just this, with no unsupported methods.
 */
public interface Refunder {
    void refund(String reference, BigDecimal amount);
}
