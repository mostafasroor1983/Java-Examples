package module13.p06_practice;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;

/**
 * Exercise 1 (virtual threads (خيوط افتراضية خفيفة تديرها JVM) + one global deadline (موعد نهائي مطلق لإنهاء العملية), final Java 21 APIs only) - account dashboard fan-out (توزيع العمل على عدة مهام بالتوازي).
 * Reference solution.
 *
 * <p>The app's home screen loads data for each of the customer's accounts (balances, pending payments) in parallel,
 * one virtual thread per account, with ONE deadline for the whole screen. Accounts answered in time are shown; late ones
 * are marked TIMED_OUT and their threads are interrupted (cancelled) so nothing keeps running after we answered;
 * failures are reported per account without failing the screen.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 *   <li>{@code newVirtualThreadPerTaskExecutor()} (Java 21): one virtual thread per task; {@code close()} waits for all tasks.</li>
 *   <li>{@code shutdownNow()}: interrupts running tasks and returns the queued ones.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 *   <li>{@code System.nanoTime()}: a monotonic clock (رتيب: لا يرجع للخلف) for measuring durations, not the time of day.</li>
 *   <li>Async failures arrive wrapped in {@code CompletionException}/{@code ExecutionException}; use {@code getCause()}.</li>
 *   <li>{@code getCause()}: the original exception; always pass it on when wrapping ({@code new X(msg, cause)}).</li>
 * </ul>
 */
public final class Exercise1DeadlineFanOut {
    private Exercise1DeadlineFanOut() {
    }

    public sealed interface Result<R> {
        record Ok<R>(R value) implements Result<R> { }

        record TimedOut<R>() implements Result<R> { }

        record Failed<R>(String error) implements Result<R> { }
    }

    public static <K, R> Map<K, Result<R>> load(List<K> keys, Function<K, R> blockingCall, Duration deadline)
            throws InterruptedException {
        long deadlineNanos = System.nanoTime() + deadline.toNanos();
        Map<K, Result<R>> out = new LinkedHashMap<>();
        ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor();
        try {
            Map<K, Future<R>> futures = new LinkedHashMap<>();
            for (K k : keys) futures.put(k, vt.submit(() -> blockingCall.apply(k)));
            for (var e : futures.entrySet()) {
                long remaining = Math.max(0, deadlineNanos - System.nanoTime()); // shared budget, not per call
                try {
                    out.put(e.getKey(), new Result.Ok<>(e.getValue().get(remaining, TimeUnit.NANOSECONDS)));
                } catch (TimeoutException te) {
                    e.getValue().cancel(true); // interrupt the straggler
                    out.put(e.getKey(), new Result.TimedOut<>());
                } catch (ExecutionException ee) {
                    out.put(e.getKey(), new Result.Failed<>(ee.getCause().getClass().getSimpleName()));
                }
            }
        } finally {
            vt.shutdownNow(); // interrupts anything still running
            vt.close();       // and waits for it: no orphaned (يتيم: متروك بلا مالك أو متابعة) threads after we return
        }
        return out;
    }
}
