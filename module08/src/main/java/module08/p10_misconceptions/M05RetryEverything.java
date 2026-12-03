package module08.p10_misconceptions;

import java.util.function.Supplier;

/**
 * Misconception 5: "Retrying (إعادة المحاولة) on any exception makes the call more reliable."
 *
 * <p><b>Why it fails:</b> a permanent error (invalid IBAN (رقم الحساب المصرفي الدولي), insufficient funds, 400 Bad Request) fails the same
 * way every time: retries only add latency (زمن الاستجابة) and load. Worse, retrying a call that may have succeeded (a timeout (مهلة زمنية قصوى)
 * after the bank processed it) without an idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) can pay twice.
 *
 * <p><b>Fix:</b> classify failures. Retry only TRANSIENT ones (timeouts, 503, connection reset), with a limit and
 * backoff, and only for idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) operations. Fail fast on permanent ones.
 *
 * <p><b>Takeaway:</b> a retry policy is a list of what is safe and useful to retry, not a loop around everything.
 */
public final class M05RetryEverything {
    private M05RetryEverything() {
    }

    public static final class TransientException extends RuntimeException {
        public TransientException(String m) {
            super(m);
        }
    }

    public static final class InvalidIbanException extends RuntimeException {
        public InvalidIbanException(String m) {
            super(m);
        }
    }

    /** BAD: three attempts for everything. */
    public static <T> T badRetry(Supplier<T> call) {
        RuntimeException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                return call.get();
            } catch (RuntimeException e) {
                last = e;
            }
        }
        throw last;
    }

    /** GOOD: retries only transient failures. */
    public static <T> T goodRetry(Supplier<T> call) {
        for (int attempt = 1; ; attempt++) {
            try {
                return call.get();
            } catch (TransientException e) {
                if (attempt == 3) {
                    throw e;
                }
                // real code: sleep with exponential backoff (تأخير أُسّي متزايد بين المحاولات) + jitter (عشوائية في التأخير لمنع تزامن المحاولات) here
            }
        }
    }
}
