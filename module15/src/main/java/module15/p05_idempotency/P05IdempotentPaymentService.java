package module15.p05_idempotency;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * P05 - Idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) payment submission: same key + same payload (حمولة الطلب: البيانات المرسلة) => same result, executed once.
 * Same key + different payload => conflict (client bug). Concurrent duplicates wait on the same in-flight future.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code computeIfAbsent(k, f)}: creates and stores a value only if the key is missing (cache / multimap idiom).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code completedFuture}/{@code failedFuture}: futures that are already done, handy for fallbacks (بديل احتياطي عند الفشل) and tests.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code join()}: like {@code get()} but throws the unchecked {@code CompletionException}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class P05IdempotentPaymentService {
    public record Request(String idempotencyKey, String accountId, BigDecimal amount) {
        /**
         * Payload comparison for conflict detection. Record equals() compares BigDecimal by scale, so a client that
         * retries (إعادة المحاولة) "10.00" after "10.0" would be told the key was reused with a DIFFERENT payload. Amounts are compared
         * with compareTo instead.
         */
        boolean samePayloadAs(Request other) {
            return accountId.equals(other.accountId) && amount.compareTo(other.amount) == 0;
        }
    }

    public record Response(String paymentId, String status) {
    }

    public static final class ConflictException extends RuntimeException {
        public ConflictException(String key) {
            super("idempotency key reused with a different payload: " + key);
        }
    }

    private record Stored(Request request, java.util.concurrent.CompletableFuture<Response> result) {
    }

    private final ConcurrentHashMap<String, Stored> store = new ConcurrentHashMap<>();
    private final AtomicInteger executions = new AtomicInteger();
    private final AtomicInteger sequence = new AtomicInteger();

    public Response submit(Request req) {
        Objects.requireNonNull(req.idempotencyKey());
        boolean[] creator = {false};
        Stored stored = store.computeIfAbsent(req.idempotencyKey(), k -> {
            creator[0] = true;
            return new Stored(req, new java.util.concurrent.CompletableFuture<>());
        });
        if (!creator[0]) {
            if (!stored.request().samePayloadAs(req)) throw new ConflictException(req.idempotencyKey());
            try {
                return stored.result().join(); // wait for / read the first caller's result
            } catch (java.util.concurrent.CompletionException e) {
                // surface the original failure (e.g. IllegalArgumentException), not the CompletableFuture wrapper
                throw e.getCause() instanceof RuntimeException re ? re : e;
            }
        }
        try {
            Response r = execute(req);
            stored.result().complete(r);
            return r;
        } catch (RuntimeException e) {
            store.remove(req.idempotencyKey(), stored); // allow retry after a failure
            stored.result().completeExceptionally(e);
            throw e;
        }
    }

    private Response execute(Request req) {
        executions.incrementAndGet();
        if (req.amount().signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        return new Response("pay-" + sequence.incrementAndGet(), "ACCEPTED");
    }

    public int executions() {
        return executions.get();
    }
}
