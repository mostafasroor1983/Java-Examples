package module13.p07_misconceptions;

import java.text.DecimalFormat;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Misconception 2: "A ThreadLocal cache of expensive objects still saves work."
 *
 * <p><b>Why it fails:</b> the ThreadLocal-cache trick (one {@code DecimalFormat} per thread, reused by many
 * tasks) assumes FEW, LONG-LIVED threads. With one virtual thread (خيوط افتراضية خفيفة تديرها JVM) per task, every task has a fresh thread, so
 * the "cache" creates one object per task: no reuse, and with millions of threads, a lot of memory.
 *
 * <p><b>Fix:</b> share an immutable (غير قابل للتغيير بعد الإنشاء), thread-safe (آمن عند الاستخدام من عدة خيوط معاً) object ({@code DateTimeFormatter}, a precompiled
 * {@code Pattern}) or create the object locally if it is cheap.
 *
 * <p><b>Takeaway:</b> with virtual threads, "per thread" means "per task".
 */
public final class M02ThreadLocalCache {
    private M02ThreadLocalCache() {
    }

    public static final AtomicInteger CREATED = new AtomicInteger();

    private static final ThreadLocal<DecimalFormat> FORMAT = ThreadLocal.withInitial(() -> {
        CREATED.incrementAndGet();
        return new DecimalFormat("#,##0.00");
    });

    /** BAD: per-thread "cache". */
    public static void badFormatAll(int tasks) {
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < tasks; i++) {
                int n = i;
                ex.submit(() -> FORMAT.get().format(n));
            }
        }
    }

    /** One shared, immutable, thread-safe formatter. */
    public static final DateTimeFormatter SHARED = DateTimeFormatter.ISO_LOCAL_DATE;

    /** GOOD: nothing per task. */
    public static int goodFormatAll(int tasks) {
        AtomicInteger formatted = new AtomicInteger();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < tasks; i++) {
                ex.submit(() -> {
                    SHARED.format(java.time.LocalDate.of(2026, 12, 2));
                    formatted.incrementAndGet();
                });
            }
        }
        return formatted.get();
    }
}
