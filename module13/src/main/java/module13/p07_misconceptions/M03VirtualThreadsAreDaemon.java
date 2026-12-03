package module13.p07_misconceptions;

import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Misconception 3: "The JVM waits for my virtual threads (خيوط افتراضية خفيفة تديرها JVM) before exiting."
 *
 * <p><b>Why it fails:</b> virtual threads are ALWAYS daemon threads ({@code setDaemon(false)} throws). When
 * {@code main} returns, the JVM exits even if a virtual thread is half-way through writing a settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) file.
 * Fire-and-forget {@code Thread.startVirtualThread(...)} at the end of a batch job loses work.
 *
 * <p><b>Fix:</b> wait explicitly: {@code join()} the thread, or use an executor in try-with-resources
 * ({@code close()} waits for all tasks), or a {@code StructuredTaskScope}.
 *
 * <p><b>Takeaway:</b> with virtual threads, waiting is your job.
 */
public final class M03VirtualThreadsAreDaemon {
    private M03VirtualThreadsAreDaemon() {
    }

    /** BAD: starts work and returns immediately. */
    public static Thread badFireAndForget(Runnable work) {
        return Thread.startVirtualThread(work);
    }

    /** GOOD: returns only after all work is done. */
    public static int goodRunAll(int tasks, Runnable work) {
        AtomicInteger done = new AtomicInteger();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < tasks; i++) {
                ex.submit(() -> {
                    work.run();
                    done.incrementAndGet();
                });
            }
        }                                   // close() waits
        return done.get();
    }
}
