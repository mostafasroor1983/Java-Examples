package module01.p07_solid.srp.good;

import java.math.BigDecimal;

/**
 * Port (منفذ: واجهة يعرّفها المجال وتنفذها البنية التحتية) for customer notifications. Separate from persistence so
 * an email outage (انقطاع الخدمة) cannot change how payments are stored (single responsibility (مسؤولية واحدة لكل صنف)).
 */
public interface Notifier {
    void paymentReceived(String customerEmail, BigDecimal amount);
}
