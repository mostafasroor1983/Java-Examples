package module09.p03_producerconsumer;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * BAD: `if` instead of `while` around wait() and notify() instead of notifyAll().
 * Spurious wake-ups (استيقاظ زائف دون إشعار) or a wake-up stolen by another producer lead to take() on an empty queue
 * (NoSuchElementException / null) or put() beyond capacity.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ArrayDeque}: the default stack ({@code push}/{@code pop}) and queue ({@code offer}/{@code poll}); no {@code null}s.</li>
 *   <li>Interruption is a polite cancel request; after catching {@code InterruptedException}, restore it with {@code Thread.currentThread().interrupt()}.</li>
 * </ul>
 */
public final class BrokenWaitNotifyQueue<T> {
    private final Deque<T> items = new ArrayDeque<>();
    private final int capacity;

    public BrokenWaitNotifyQueue(int capacity) {
        this.capacity = capacity;
    }

    public synchronized void put(T item) throws InterruptedException {
        if (items.size() == capacity) {
            wait();
        }
        items.addLast(item); // may exceed capacity if woken while still full
        notify();
    }

    public synchronized T take() throws InterruptedException {
        if (items.isEmpty()) {
            wait();
        }
        T item = items.pollFirst(); // may be null if woken while still empty
        notify();
        return item;
    }

    public synchronized int size() {
        return items.size();
    }
}
