package module06.p12_misconceptions;

import java.util.List;

/**
 * Misconception 1: "peek runs for every element, so I can put logic (audit (التدقيق), metrics) in it."
 *
 * <p><b>Why it fails:</b> {@code peek} only runs if the pipeline actually needs to pull elements through.
 * Since Java 9, {@code count()} on a stream whose size is known up front (a list, no {@code filter}) returns
 * the size directly and skips the whole pipeline, so the audit records nothing. Short-circuiting (إيقاف مبكر عند معرفة النتيجة) operations
 * ({@code findFirst}, {@code anyMatch}, {@code limit}) also skip elements.
 *
 * <p><b>Fix:</b> do side effects (أثر جانبي: تغيير حالة خارج الدالة) explicitly: a {@code for} loop or {@code forEach}, then count.
 *
 * <p><b>Takeaway:</b> {@code peek} is for debugging; the stream may legally never call it.
 */
public final class M01PeekForLogic {
    private M01PeekForLogic() {
    }

    /** BAD: relies on peek to audit each payment. */
    public static long badAuditAndCount(List<String> paymentIds, List<String> audit) {
        return paymentIds.stream().peek(audit::add).count();
    }

    /** GOOD: the side effect is a real step. */
    public static long goodAuditAndCount(List<String> paymentIds, List<String> audit) {
        paymentIds.forEach(audit::add);
        return paymentIds.size();
    }
}
