package module09.p09_misconceptions;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Misconception 3: "Calling thread.run() runs the code in a new thread."
 *
 * <p><b>Why it fails:</b> {@code run()} is an ordinary method call: the code runs on the CALLER's thread and
 * the caller waits for it. Only {@code start()} asks the JVM to create a new thread that then calls
 * {@code run()}. Code "made asynchronous" with {@code run()} is still fully blocking.
 *
 * <p><b>Fix:</b> {@code start()} (or, better, submit to an executor).
 *
 * <p><b>Takeaway:</b> {@code start()} creates concurrency; {@code run()} is just the task body.
 */
public final class M03RunIsNotStart {
    private M03RunIsNotStart() {
    }

    /** BAD: returns the name of the thread that ran the task. */
    public static String badRunsOn() {
        AtomicReference<String> name = new AtomicReference<>();
        new Thread(() -> name.set(Thread.currentThread().getName()), "worker").run();
        return name.get();
    }

    /** GOOD. */
    public static String goodRunsOn() throws InterruptedException {
        AtomicReference<String> name = new AtomicReference<>();
        Thread t = new Thread(() -> name.set(Thread.currentThread().getName()), "worker");
        t.start();
        t.join();
        return name.get();
    }
}
