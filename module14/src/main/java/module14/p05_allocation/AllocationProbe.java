package module14.p05_allocation;

import java.lang.management.ManagementFactory;

/**
 * Measures bytes allocated by the CURRENT thread while running a task, using the HotSpot-specific
 * {@code com.sun.management.ThreadMXBean#getCurrentThreadAllocatedBytes} (JDK 14+; the per-thread-id form exists since 6u25).
 *
 * <p>Allocation rate (معدل تخصيص الذاكرة) is the main driver of young-GC frequency. In a payment service, cutting allocation per request
 * (boxing (تغليف القيم الأولية في كائنات وفكها), BigDecimal temporaries, string building for logs that are filtered out anyway) often improves p99 (المئين 99: زمن أبطأ 1٪ من الطلبات) latency (زمن الاستجابة)
 * more than any CPU micro-optimisation. In production, use JFR ({@code jdk.ObjectAllocationSample}) or async-profiler
 * in allocation mode instead of instrumenting code.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ThreadMXBean}: JVM monitoring; {@code findDeadlockedThreads()} detects deadlocks (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر).</li>
 *   <li>{@code ManagementFactory}: JMX beans for memory, GC, threads and class loading statistics.</li>
 * </ul>
 */
public final class AllocationProbe {
    private AllocationProbe() {
    }

    public static boolean supported() {
        return ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean t
                && t.isThreadAllocatedMemorySupported() && t.isThreadAllocatedMemoryEnabled();
    }

    /** @return bytes allocated by this thread during {@code task}, or -1 if unsupported on this JVM */
    public static long allocatedBytes(Runnable task) {
        if (!(ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean mx) || !supported()) {
            task.run();
            return -1;
        }
        long before = mx.getCurrentThreadAllocatedBytes();
        task.run();
        return mx.getCurrentThreadAllocatedBytes() - before;
    }
}
