package module08.p06_response;

import module08.p01_hierarchy.InsufficientFundsException;
import module08.p01_hierarchy.InvalidPaymentException;
import module08.p01_hierarchy.PaymentException;
import module08.p01_hierarchy.PaymentProviderException;
import module08.p05_circuitbreaker.CircuitBreaker;

import java.util.Map;
import java.util.Objects;

/**
 * API error body. Maps domain exceptions to HTTP status + stable code + safe message.
 * Internal details (stack traces, SQL, provider payloads (حمولة الطلب: البيانات المرسلة)) never leak to the client.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Pattern matching for switch (Java 21): {@code case Type t ->}; {@code when} adds a guard; no {@code default} needed for sealed types (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً).</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code toPlainString()}: the number without scientific notation ({@code 1000}, not {@code 1E+3}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 * </ul>
 */
public record PaymentErrorResponse(int status, String code, String message, boolean retryable, Map<String, String> details) {

    public PaymentErrorResponse {
        Objects.requireNonNull(code);
        Objects.requireNonNull(message);
        details = Map.copyOf(details);
    }

    public static PaymentErrorResponse from(Throwable t) {
        return switch (t) {
            case InsufficientFundsException e -> new PaymentErrorResponse(402, e.code(), "Insufficient funds", false,
                    Map.of("available", e.available().toPlainString(), "requested", e.requested().toPlainString()));
            case InvalidPaymentException e -> new PaymentErrorResponse(400, e.code(), e.getMessage(), false, Map.of());
            case PaymentProviderException e -> new PaymentErrorResponse(e.retryable() ? 503 : 502, e.code(),
                    "Payment provider unavailable", e.retryable(), Map.of());
            case CircuitBreaker.CircuitOpenException e -> new PaymentErrorResponse(503, "CIRCUIT_OPEN", "Service temporarily unavailable", true, Map.of());
            case PaymentException e -> new PaymentErrorResponse(500, e.code(), "Payment failed", e.retryable(), Map.of());
            case IllegalArgumentException e -> new PaymentErrorResponse(400, "BAD_REQUEST", "Invalid request", false, Map.of());
            default -> new PaymentErrorResponse(500, "INTERNAL_ERROR", "Unexpected error", false, Map.of());
        };
    }
}
