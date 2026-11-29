package module08.p09_practice;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Exercise 2 (failure handling across steps, suppressed exceptions (استثناء مكبوت مرفق بالاستثناء الأساسي), escalation) - compensating transfer. Reference solution.
 *
 * <p>The debit (قيد خصم من الحساب) and credit happen in two different systems (no shared transaction). Steps:
 * <ol>
 *   <li>Debit the source. If this fails, nothing happened: rethrow.</li>
 *   <li>Credit the destination. If this fails, COMPENSATE by re-crediting the source.</li>
 *   <li>If the compensation (إجراء تعويضي يعكس أثر خطوة سابقة) fails as well, money is in limbo: throw {@link ManualInterventionRequired}, carrying the credit
 *   failure as the cause and the compensation failure as a SUPPRESSED exception, so operations sees both.</li>
 * </ol>
 * This is the smallest possible saga (سلسلة معاملات محلية مع خطوات تعويض عند الفشل); real ones persist each step so they survive a crash (module15 P16, module16 docs/09).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 * </ul>
 */
public final class Exercise2CompensatingTransfer {
    private Exercise2CompensatingTransfer() {
    }

    public interface AccountSystem {
        void debit(String account, BigDecimal amount);

        void credit(String account, BigDecimal amount);
    }

    public enum Result { COMPLETED, COMPENSATED }

    public static final class ManualInterventionRequired extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final String transferId;

        public ManualInterventionRequired(String transferId, Throwable creditFailure, Throwable compensationFailure) {
            super("transfer " + transferId + " needs manual intervention: credit and compensation both failed", creditFailure);
            this.transferId = transferId;
            addSuppressed(compensationFailure);
        }

        public String transferId() {
            return transferId;
        }
    }

    public static Result transfer(String transferId, AccountSystem source, String from, AccountSystem target, String to,
                                  BigDecimal amount) {
        Objects.requireNonNull(transferId);
        if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        source.debit(from, amount); // failure here: nothing to undo, propagate (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط) as-is
        try {
            target.credit(to, amount);
            return Result.COMPLETED;
        } catch (RuntimeException creditFailure) {
            try {
                source.credit(from, amount); // compensation
                return Result.COMPENSATED;
            } catch (RuntimeException compensationFailure) {
                throw new ManualInterventionRequired(transferId, creditFailure, compensationFailure);
            }
        }
    }
}
