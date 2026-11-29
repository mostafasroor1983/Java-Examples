package module09.p07_context;

import java.util.Optional;

/**
 * Per-request correlation id (معرّف ترابط لتتبع الطلب عبر الخدمات) held in a ThreadLocal, the same mechanism behind SLF4J's MDC (سياق تشخيصي يُضاف تلقائياً لكل سطر سجل) and many tracing libraries.
 *
 * <p>Two classic bugs with thread pools (مجموعة خيوط يُعاد استخدامها):
 * <ol>
 *   <li><b>Lost context</b>: work submitted to an executor runs on a pool thread whose ThreadLocal is empty, so logs
 *   for half the payment flow have no correlation id and an incident cannot be traced end to end.</li>
 *   <li><b>Leaked context</b>: a pool thread that set the id and never cleared it carries the PREVIOUS request's id
 *   into the next task, so customer A's logs show up under customer B's trace. That is a privacy and audit (التدقيق) problem.</li>
 * </ol>
 * Fix: {@link ContextPropagatingExecutor} captures at submit time and restores+clears around each task.
 * Java 21 offers ScopedValue (module13), which is immutable (غير قابل للتغيير بعد الإنشاء) and bounded to a scope, so neither bug can happen.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Optional.ofNullable(x)}: empty if {@code x} is {@code null}.</li>
 *   <li>{@code ThreadLocal}: one value per thread; call {@code remove()} in thread pools or it leaks to the next task.</li>
 * </ul>
 */
public final class CorrelationContext {
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private CorrelationContext() {
    }

    public static Optional<String> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static void set(String correlationId) {
        CURRENT.set(correlationId);
    }

    public static void clear() {
        CURRENT.remove(); // remove(), not set(null): avoids keeping the entry in the thread's map
    }
}
