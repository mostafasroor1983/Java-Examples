package module15.p19_misconceptions;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Misconception 1: "Idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) means: same key, return the stored response."
 *
 * <p><b>Why it fails:</b> a client bug (or an attacker) reuses key K1 for a DIFFERENT payment (another amount or
 * beneficiary (المستفيد الذي يستلم الأموال)). Returning the stored response tells the client "your 500 EUR payment succeeded" when only the
 * earlier 5 EUR payment exists.
 *
 * <p><b>Fix:</b> store a fingerprint of the request with the key. Same key + same fingerprint: replay the stored
 * response. Same key + different fingerprint: reject (HTTP 422/409).
 *
 * <p><b>Takeaway:</b> an idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) identifies ONE request, so check that it is the same request.
 */
public final class M01IdempotencyPayload {
    private M01IdempotencyPayload() {
    }

    public record PaymentRequest(String beneficiary, String amount) {
    }

    /** BAD: key only. */
    public static final class BadService {
        private final Map<String, String> responses = new ConcurrentHashMap<>();

        public String pay(String key, PaymentRequest req) {
            return responses.computeIfAbsent(key, k -> "PAID " + req.amount() + " to " + req.beneficiary());
        }
    }

    private record Stored(PaymentRequest request, String response) {
    }

    /** GOOD: key + request fingerprint (here the request itself; in production a hash of the body). */
    public static final class GoodService {
        private final Map<String, Stored> responses = new ConcurrentHashMap<>();

        public String pay(String key, PaymentRequest req) {
            Stored s = responses.computeIfAbsent(key,
                    k -> new Stored(req, "PAID " + req.amount() + " to " + req.beneficiary()));
            if (!s.request().equals(req)) {
                throw new IllegalArgumentException("idempotency key reused with a different request");
            }
            return s.response();
        }
    }
}
