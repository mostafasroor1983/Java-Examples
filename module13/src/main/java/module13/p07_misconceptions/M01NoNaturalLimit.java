package module13.p07_misconceptions;

import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Misconception 1: "The thread pool (مجموعة خيوط يُعاد استخدامها) size still limits how hard I hit the database."
 *
 * <p><b>Why it fails:</b> with platform-thread pools, "20 threads" silently meant "at most 20 concurrent DB
 * calls". With {@code newVirtualThreadPerTaskExecutor()} there is no pool: 10,000 requests become 10,000
 * concurrent DB calls, the connection pool times out and the partner API rate-limits you.
 *
 * <p><b>Fix:</b> limit the RESOURCE, not the threads: a {@code Semaphore} sized to what the downstream (الخدمة التالية التي نستدعيها) accepts
 * (or the connection pool itself, with a short acquire timeout (مهلة زمنية قصوى)).
 *
 * <p><b>Takeaway:</b> virtual threads (خيوط افتراضية خفيفة تديرها JVM) remove the accidental throttle (إبطاء أو تقييد معدل الطلبات); add an explicit one.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Executors.newVirtualThreadPerTaskExecutor()}: a new virtual thread for each task; no queue, no limit.</li>
 *   <li>{@code Semaphore.acquire()/release()}: at most N holders at a time; blocking in a virtual thread is cheap.</li>
 * </ul>
 */
public final class M01NoNaturalLimit {
    private M01NoNaturalLimit() {
    }

    /** Fake downstream: records the highest number of concurrent callers. */
    public static final class Database {
        private final AtomicInteger active = new AtomicInteger();
        private final AtomicInteger maxActive = new AtomicInteger();

        public void query() {
            int now = active.incrementAndGet();
            maxActive.accumulateAndGet(now, Math::max);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                active.decrementAndGet();
            }
        }

        public int maxActive() {
            return maxActive.get();
        }
    }

    /** BAD: every request queries at once. */
    public static void badHandle(int requests, Database db) {
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < requests; i++) {
                ex.submit(db::query);
            }
        }
    }

    /** GOOD: at most {@code limit} concurrent queries. */
    public static void goodHandle(int requests, Database db, int limit) {
        Semaphore permits = new Semaphore(limit);
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < requests; i++) {
                ex.submit(() -> {
                    permits.acquireUninterruptibly();
                    try {
                        db.query();
                    } finally {
                        permits.release();
                    }
                });
            }
        }
    }
}
