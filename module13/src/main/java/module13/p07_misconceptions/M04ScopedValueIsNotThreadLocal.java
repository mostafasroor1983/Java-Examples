package module13.p07_misconceptions;

/**
 * Misconception 4: "ScopedValue is just a faster ThreadLocal; I can set it and read it later."
 *
 * <p><b>Why it fails:</b> a {@code ScopedValue} has no {@code set()}. It is bound for the duration of a
 * {@code where(...).run(...)} call and automatically unbound afterwards. Code that expects to read the tenant
 * after the scope (as with a leaked ThreadLocal) gets {@code NoSuchElementException}, which is the point: no
 * context can leak into the next task. A nested {@code where} rebinds it only for the inner call.
 *
 * <p><b>Fix:</b> structure the code so everything that needs the value runs INSIDE the scope; pass values out
 * as return values, not through the context.
 *
 * <p><b>Takeaway:</b> ThreadLocal = mutable (قابل للتغيير بعد الإنشاء), lives with the thread; ScopedValue = immutable (غير قابل للتغيير بعد الإنشاء), lives with the call.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ScopedValue.where(key, value).run(op)}: binds {@code key} only while {@code op} runs.</li>
 *   <li>{@code key.isBound()}: whether a binding exists in the current scope.</li>
 * </ul>
 */
public final class M04ScopedValueIsNotThreadLocal {
    private M04ScopedValueIsNotThreadLocal() {
    }

    public static final ThreadLocal<String> TENANT_TL = new ThreadLocal<>();
    public static final ScopedValue<String> TENANT = ScopedValue.newInstance();

    /** BAD: sets a ThreadLocal and forgets it; it is still visible after the request. */
    public static void badHandle(String tenant, Runnable body) {
        TENANT_TL.set(tenant);
        body.run();
    }

    /** GOOD: bound only while body runs. */
    public static void goodHandle(String tenant, Runnable body) {
        ScopedValue.where(TENANT, tenant).run(body);
    }
}
