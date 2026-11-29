package module01.p07_solid.dip.good;

import java.math.BigDecimal;

/** Abstraction (التجريد: إظهار الأساسي وإخفاء التفاصيل) owned by the high-level module. */
public interface Ledger {
    void record(String from, String to, BigDecimal amount);
}
