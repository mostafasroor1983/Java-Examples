package module08.p10_misconceptions;

import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 1: "Catching the exception and logging it is handling it."
 *
 * <p><b>Why it fails:</b> after the catch block the method returns normally, so the caller believes the
 * transfer to the bank succeeded and marks the payment SETTLED. The log line is the only trace, and nobody
 * reads it until the customer complains.
 *
 * <p><b>Fix:</b> only catch what you can actually handle (retry (إعادة المحاولة), fall back, compensate). Otherwise let it
 * propagate (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط), or translate it into an explicit failure result that the caller must look at.
 *
 * <p><b>Takeaway:</b> handling means the system ends in a correct state; logging alone is not handling.
 */
public final class M01CatchAndLog {
    private M01CatchAndLog() {
    }

    public interface BankGateway {
        void send(String paymentId);
    }

    public enum Status { SETTLED, FAILED }

    /** BAD: swallows the failure. */
    public static final class BadSettlement {
        private final BankGateway gateway;
        public final List<String> log = new ArrayList<>();

        public BadSettlement(BankGateway gateway) {
            this.gateway = gateway;
        }

        public Status settle(String paymentId) {
            try {
                gateway.send(paymentId);
            } catch (RuntimeException e) {
                log.add("error sending " + paymentId + ": " + e.getMessage());
            }
            return Status.SETTLED;          // reached even when send failed
        }
    }

    /** GOOD: the outcome reflects what happened. */
    public static final class GoodSettlement {
        private final BankGateway gateway;

        public GoodSettlement(BankGateway gateway) {
            this.gateway = gateway;
        }

        public Status settle(String paymentId) {
            try {
                gateway.send(paymentId);
                return Status.SETTLED;
            } catch (RuntimeException e) {
                return Status.FAILED;       // explicit, and the caller has to deal with it
            }
        }
    }
}
