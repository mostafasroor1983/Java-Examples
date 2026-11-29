package module08.p09_practice;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeoutException;

/**
 * Exercise 1 (exception hierarchies, cause chains, safe error responses) - map any exception to an API error.
 * Reference solution.
 *
 * <p>Exceptions arrive wrapped ({@code CompletionException -> ExecutionException -> SocketTimeoutException}), so the
 * classifier walks the cause chain and uses the most specific KNOWN cause. Unknown exceptions map to 500 with a generic
 * message: internal messages (SQL, hostnames, stack details) are never returned to clients. The walk is protected
 * against cycles (a cause chain can be circular).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class Exercise1ErrorClassifier {
    private Exercise1ErrorClassifier() {
    }

    public record ApiError(int status, String code, boolean retryable, String message) { }

    /** Domain exception with a client-safe message. */
    public static final class BusinessRuleException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final String code;

        public BusinessRuleException(String code, String clientMessage) {
            super(clientMessage);
            this.code = Objects.requireNonNull(code);
        }

        public String code() {
            return code;
        }
    }

    public static ApiError classify(Throwable t) {
        Set<Throwable> seen = new HashSet<>();
        for (Throwable c = t; c != null && seen.add(c); c = c.getCause()) {
            if (c instanceof BusinessRuleException b) return new ApiError(422, b.code(), false, b.getMessage());
            if (c instanceof IllegalArgumentException) return new ApiError(400, "INVALID_REQUEST", false, "The request is invalid.");
            if (c instanceof SocketTimeoutException || c instanceof TimeoutException) {
                return new ApiError(504, "UPSTREAM_TIMEOUT", true, "The payment is being processed.");
            }
            if (c instanceof IOException) return new ApiError(503, "UPSTREAM_UNAVAILABLE", true, "Please retry later.");
        }
        return new ApiError(500, "INTERNAL_ERROR", false, "Unexpected error."); // never t.getMessage()
    }
}
