package module13.p06_practice;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Exercise 2 (custom StructuredTaskScope + ScopedValue, Java 21 PREVIEW APIs) - sanctions screening (فحص قوائم العقوبات الدولية) quorum (نصاب: الحد الأدنى من الموافقات المطلوبة).
 * Reference solution.
 *
 * <p>A payee (المستفيد من الدفعة) is screened by 3 independent providers in parallel:
 * <ul>
 *   <li>any provider reports a HIT: BLOCK immediately and cancel the others;</li>
 *   <li>at least {@code quorum} providers report CLEAR: APPROVE, cancelling the rest;</li>
 *   <li>otherwise (failures, deadline (موعد نهائي مطلق لإنهاء العملية) reached): REVIEW by a human. Never auto-approve on missing answers.</li>
 * </ul>
 * The policy lives in {@code handleComplete}, which the scope calls as each subtask finishes. The request id is bound
 * with a {@link ScopedValue} and is visible inside every forked subtask, for audit (التدقيق) logging, without passing parameters.
 *
 * <p>Preview: {@code StructuredTaskScope} and {@code ScopedValue} are preview APIs in Java 21 (incubator in 19/20) and
 * their shape changed in later releases. This module compiles with {@code --enable-preview}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code ScopedValue} (Java 21 preview): an immutable (غير قابل للتغيير بعد الإنشاء) value visible only inside a scope; replaces ThreadLocal for context.</li>
 *   <li>{@code StructuredTaskScope} (Java 21 preview): subtasks live inside a scope; failure or timeout (مهلة زمنية قصوى) cancels the rest.</li>
 *   <li>try-with-resources: closes resources in reverse order; a failure in {@code close()} is added as a suppressed exception (استثناء مكبوت مرفق بالاستثناء الأساسي).</li>
 * </ul>
 */
public final class Exercise2SanctionsQuorum {
    private Exercise2SanctionsQuorum() {
    }

    public enum Verdict { CLEAR, HIT }

    public enum Decision { APPROVE, BLOCK, REVIEW }

    public static final ScopedValue<String> REQUEST_ID = ScopedValue.newInstance();

    private static final class QuorumScope extends StructuredTaskScope<Verdict> {
        private final int quorum;
        private final AtomicInteger clears = new AtomicInteger();
        private final AtomicBoolean hit = new AtomicBoolean();

        QuorumScope(int quorum) {
            this.quorum = quorum;
        }

        @Override
        protected void handleComplete(Subtask<? extends Verdict> subtask) {
            if (subtask.state() != Subtask.State.SUCCESS) return; // failures simply do not count towards the quorum
            if (subtask.get() == Verdict.HIT) {
                hit.set(true);
                shutdown(); // cancel the remaining providers
            } else if (clears.incrementAndGet() >= quorum) {
                shutdown();
            }
        }

        Decision decision() {
            if (hit.get()) return Decision.BLOCK;
            return clears.get() >= quorum ? Decision.APPROVE : Decision.REVIEW;
        }
    }

    public static Decision screen(String requestId, List<Callable<Verdict>> providers, int quorum, Instant deadline)
            throws Exception {
        if (quorum < 1 || quorum > providers.size()) throw new IllegalArgumentException("invalid quorum");
        return ScopedValue.callWhere(REQUEST_ID, requestId, () -> {
            try (var scope = new QuorumScope(quorum)) {
                providers.forEach(scope::fork); // subtasks inherit the REQUEST_ID binding
                try {
                    scope.joinUntil(deadline);
                } catch (TimeoutException e) {
                    // deadline: decide on what we have (close() cancels the stragglers)
                }
                return scope.decision();
            }
        });
    }
}
