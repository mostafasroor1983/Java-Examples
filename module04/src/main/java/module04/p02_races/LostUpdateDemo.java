package module04.p02_races;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Demonstrates lost updates (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر) with a plain HashMap vs. correct results with CHM.merge / LongAdder.
 * Each `run*` method spins N threads incrementing M times and returns the observed total.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code LongAdder}: striped counter (تقسيم القفل/العداد إلى شرائح لتقليل التنافس), faster than AtomicLong under contention (تنافس الخيوط على المورد نفسه); {@code sum()} is not a snapshot (لقطة متسقة للحالة في لحظة واحدة).</li>
 *   <li>{@code CountDownLatch}: one-shot gate; {@code await()} blocks until {@code countDown()} was called N times.</li>
 *   <li>{@code Thread.ofPlatform()} (Java 21): builder for normal OS threads (name, daemon...).</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class LostUpdateDemo {
    private LostUpdateDemo() {
    }

    /**
     * BAD: plain HashMap with read-modify-write. Result is usually < threads*iterations, may even corrupt the map.
     */
    public static long runUnsafe(int threads, int iterations) throws InterruptedException {
        Map<String, Long> counts = new HashMap<>();
        counts.put("k", 0L);

        //counts HashMap is shared by many threads, it is race condition
        runAll(threads, () -> {
            for (int i = 0; i < iterations; i++) {
                counts.put("k", counts.get("k") + 1); // possiblity for lost update.
            }
        });
        Long v = counts.get("k");
        return v == null ? -1 : v;
    }

    /**
     * BAD: CHM but still get+put (compound action).
     */
    public static long runCompoundOnChm(int threads, int iterations) throws InterruptedException {
        ConcurrentHashMap<String, Long> counts = new ConcurrentHashMap<>();
        counts.put("k", 0L);
        runAll(threads, () -> {
            for (int i = 0; i < iterations; i++) {
                counts.put("k", counts.get("k") + 1); // CHM gurantee atomic one method call, not atomic sequence of calls
            }
        });
        return counts.get("k");
    }

    /**
     * GOOD: merge is atomic per key.
     */
    public static long runMerge(int threads, int iterations) throws InterruptedException {
        ConcurrentHashMap<String, Long> counts = new ConcurrentHashMap<>();
        runAll(threads, () -> {
            for (int i = 0; i < iterations; i++) {
                counts.merge("k", 1L, Long::sum);
            }
        });
        return counts.get("k");
    }


    /**
     * GOOD: LongAdder spreads contention across cells; sum() at the end.
     */
    public static long runAtomicLong(int threads, int iterations) throws InterruptedException {
        AtomicLong atomicLong = new AtomicLong();
        runAll(threads, () -> {
            for (int i = 0; i < iterations; i++) atomicLong.incrementAndGet();
        });
        return atomicLong.get();
    }

    /**
     * GOOD: LongAdder spreads contention across cells; sum() at the end.
     */
    public static long runLongAdder(int threads, int iterations) throws InterruptedException {
        LongAdder adder = new LongAdder();
        runAll(threads, () -> {
            for (int i = 0; i < iterations; i++) adder.increment();
        });
        return adder.sum();
    }

    private static void runAll(int threads, Runnable body) throws InterruptedException {
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            Thread.ofPlatform().start(() -> {
                try {
                    start.await();
                    body.run();
                } catch (Throwable ignored) {
                    // HashMap corruption may throw; we only care about the count
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await();
    }
}
