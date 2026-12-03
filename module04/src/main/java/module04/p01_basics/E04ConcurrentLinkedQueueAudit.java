package module04.p01_basics;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Simple example 4: {@link ConcurrentLinkedQueue}, a fast non-blocking FIFO queue.
 *
 * <p>Many threads can {@code add} at once without locks. It never blocks: {@code poll} returns {@code null} when
 * empty. Use it when nobody needs to wait for items (for waiting, use a {@code BlockingQueue}). It is unbounded,
 * so make sure it is drained.
 */
public final class E04ConcurrentLinkedQueueAudit {
    private final Queue<String> events = new ConcurrentLinkedQueue<>();

    public void log(String event) {
        events.add(event);
    }

    /** Removes and returns everything logged so far, oldest first. */
    public List<String> drain() {
        List<String> out = new ArrayList<>();
        String e;
        while ((e = events.poll()) != null) {
            out.add(e);
        }
        return out;
    }
}
