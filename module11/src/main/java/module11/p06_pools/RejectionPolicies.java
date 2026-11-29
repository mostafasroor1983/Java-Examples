package module11.p06_pools;

import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The four built-ins plus a custom "count and drop" used for metrics.
 * AbortPolicy (default): throw RejectedExecutionException -> caller sheds load.
 * CallerRunsPolicy: the submitting thread runs the task -> natural back-pressure, but blocks e.g. a request thread.
 * DiscardPolicy / DiscardOldestPolicy: silent loss -> almost never acceptable for payments.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code ThreadPoolExecutor}: core/max threads, a bounded queue and a rejection policy for overload.</li>
 * </ul>
 */
public final class RejectionPolicies {
    private RejectionPolicies() {
    }

    public static RejectedExecutionHandler abort() {
        return new ThreadPoolExecutor.AbortPolicy();
    }

    public static RejectedExecutionHandler callerRuns() {
        return new ThreadPoolExecutor.CallerRunsPolicy();
    }

    public static RejectedExecutionHandler discard() {
        return new ThreadPoolExecutor.DiscardPolicy();
    }

    public static final class CountingDrop implements RejectedExecutionHandler {
        private final AtomicInteger dropped = new AtomicInteger();

        @Override
        public void rejectedExecution(Runnable r, ThreadPoolExecutor executor) {
            dropped.incrementAndGet();
        }

        public int dropped() {
            return dropped.get();
        }
    }
}
