package module09.p03_producerconsumer;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Bounded buffer with wait/notifyAll: the classic interview implementation.
 * Rules: always wait() in a loop re-checking the condition; use notifyAll() to avoid lost wake-ups.
 *
 * <p><b>Thread safety:</b> YES. Every method is {@code synchronized}, so only one thread at a time changes the
 * queue. A full {@code put} or an empty {@code take} waits ({@code wait()}) and re-checks in a {@code while} loop
 * when woken, because the situation may have changed again. {@code notifyAll()} wakes every waiting thread so the
 * right one can continue. In real code, use {@code ArrayBlockingQueue}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ArrayDeque}: the default stack ({@code push}/{@code pop}) and queue ({@code offer}/{@code poll}); no {@code null}s.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class WaitNotifyQueue<T> {
    private final Deque<T> items = new ArrayDeque<>();
    private final int capacity;

    public WaitNotifyQueue(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
    }

    public synchronized void put(T item) throws InterruptedException {
        while (items.size() == capacity) {
            wait(); // releases the monitor while waiting
        }
        items.addLast(item);
        notifyAll(); // wake consumers (and other producers; they re-check and go back to sleep)
    }

    public synchronized T take() throws InterruptedException {
        while (items.isEmpty()) {
            wait();
        }
        T item = items.pollFirst();
        notifyAll();
        return item;
    }

    public synchronized int size() {
        return items.size();
    }
}
