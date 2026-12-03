package module12.p11_misconceptions;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Misconception 5: "supplyAsync without an executor is fine for HTTP/DB calls."
 *
 * <p><b>Why it fails:</b> without an executor, async stages run on {@code ForkJoinPool.commonPool()}, which
 * has only (cores - 1) threads and is SHARED by the whole JVM (parallel streams, other libraries). A few slow
 * blocking calls occupy every thread and unrelated work everywhere stalls.
 *
 * <p><b>Fix:</b> pass a dedicated, bounded executor per kind of dependency (or virtual threads (خيوط افتراضية خفيفة تديرها JVM) on Java 21).
 *
 * <p><b>Takeaway:</b> every {@code *Async} call that blocks needs an executor argument.
 */
public final class M05CommonPoolForBlocking {
    private M05CommonPoolForBlocking() {
    }

    /** BAD: runs on the shared common pool. */
    public static CompletableFuture<String> badLookup() {
        return CompletableFuture.supplyAsync(() -> Thread.currentThread().getName());
    }

    /** GOOD. */
    public static CompletableFuture<String> goodLookup(Executor ioPool) {
        return CompletableFuture.supplyAsync(() -> Thread.currentThread().getName(), ioPool);
    }
}
