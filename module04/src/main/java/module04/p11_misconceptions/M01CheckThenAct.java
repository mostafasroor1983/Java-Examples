package module04.p11_misconceptions;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Misconception 1: "ConcurrentHashMap makes my code thread-safe (آمن عند الاستخدام من عدة خيوط معاً)."
 *
 * <p><b>Reality:</b> every single CHM call is atomic, but a sequence of calls is not. {@code containsKey} then
 * {@code put} is a check-then-act: two threads can both see "absent" and both insert, so the same payment id is
 * accepted twice and the second write silently overwrites the first.
 *
 * <p><b>Fix:</b> express the whole decision as ONE map operation: {@code putIfAbsent}, {@code computeIfAbsent},
 * {@code compute} or {@code merge}.
 * <p>The return value tells you whether you won.
 * <p>The {@code betweenCheckAndAct} hook exists only so tests can force the race deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل).
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class M01CheckThenAct {
    private M01CheckThenAct() {
    }

    public record Payment(String id, BigDecimal amount) {
    }

    /** BAD: two atomic calls are not one atomic decision. */
    public static final class BadPaymentRegistry {
        private final Map<String, Payment> payments = new ConcurrentHashMap<>();

        public boolean register(Payment p, Runnable betweenCheckAndAct) {
            if (!payments.containsKey(p.id())) {     // check
                // barrier.await(5, TimeUnit.SECONDS); to make concurrent and parallel for multi-threads put at the same time
                betweenCheckAndAct.run();            // another thread can pass the same check here
                payments.put(p.id(), p);             // act: may overwrite the other thread's payment
                return true;
            }
            return false;
        }

        public Payment get(String id) {
            return payments.get(id);
        }
    }

    /** GOOD: one atomic operation decides; exactly one caller sees {@code null} (the winner). */
    public static final class GoodPaymentRegistry {
        private final Map<String, Payment> payments = new ConcurrentHashMap<>();

        public boolean register(Payment p, Runnable beforeDecision) {
            // barrier.await(5, TimeUnit.SECONDS); to make concurrent and parallel for multi-threads put at the same time
            beforeDecision.run();     // same hook position: cannot break atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) here
            return payments.putIfAbsent(p.id(), p) == null;
        }

        public Payment get(String id) {
            return payments.get(id);
        }
    }
}
