package module11.p08_misconceptions;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Misconception 5: "ThreadPoolExecutor starts threads up to maximumPoolSize before it queues tasks."
 *
 * <p><b>Why it fails:</b> the real order is: (1) start threads up to CORE size, (2) then QUEUE, (3) only when
 * the queue is full, start threads up to MAX, (4) then reject. With an unbounded queue step 3 never happens:
 * a pool configured "2 core, 50 max" runs with 2 threads forever while the backlog grows.
 *
 * <p><b>Fix:</b> use a bounded queue (so the pool can grow and eventually reject), or set core = max.
 *
 * <p><b>Takeaway:</b> with an unbounded queue, maximumPoolSize is ignored.
 */
public final class M05PoolGrowth {
    private M05PoolGrowth() {
    }

    /** BAD: max=10 looks generous, but the unbounded queue keeps it at 2. */
    public static ThreadPoolExecutor badPool() {
        return new ThreadPoolExecutor(2, 10, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
    }

    /** GOOD: bounded queue: once 2 tasks wait, extra threads start (up to 10), then rejection. */
    public static ThreadPoolExecutor goodPool() {
        return new ThreadPoolExecutor(2, 10, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(2));
    }
}
