package module15.p19_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Misconception 6: "Events submitted in order to a thread pool (مجموعة خيوط يُعاد استخدامها) are processed in order."
 *
 * <p><b>Why it fails:</b> a pool with several threads runs tasks in parallel. If "Deposit 100" is slow (a GC
 * pause, a slow DB call), "Withdraw 80" for the same account, submitted later, can run first and be rejected
 * for insufficient funds.
 *
 * <p><b>Fix:</b> keep order PER KEY: route every event of an account to the same single-threaded lane
 * ({@code lanes[floorMod(key.hashCode(), n)]}), like Kafka partitions. Different accounts still run in parallel.
 *
 * <p><b>Takeaway:</b> parallelism across keys, sequence within a key.
 */
public final class M06PerKeyOrdering {
    private M06PerKeyOrdering() {
    }

    /** BAD: one shared multi-threaded pool. */
    public static final class SharedPool {
        private final ExecutorService pool = Executors.newFixedThreadPool(4);

        public void submit(String account, Runnable event) {
            pool.execute(event);
        }

        public void shutdown() {
            pool.shutdownNow();
        }
    }

    /** GOOD: striped single-thread lanes. */
    public static final class KeyedLanes {
        private final List<ExecutorService> lanes = new ArrayList<>();

        public KeyedLanes(int n) {
            for (int i = 0; i < n; i++) {
                lanes.add(Executors.newSingleThreadExecutor());
            }
        }

        public void submit(String account, Runnable event) {
            lanes.get(Math.floorMod(account.hashCode(), lanes.size())).execute(event);
        }

        public void shutdown() {
            lanes.forEach(ExecutorService::shutdownNow);
        }
    }

    /** Helper: an event that records itself when processed. */
    public static Runnable event(String name, List<String> processed, Consumer<String> before) {
        return () -> {
            before.accept(name);
            synchronized (processed) {
                processed.add(name);
            }
        };
    }
}
