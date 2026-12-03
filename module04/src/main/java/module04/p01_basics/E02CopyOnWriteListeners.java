package module04.p01_basics;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Simple example 2: {@link CopyOnWriteArrayList}, a list that is read often and changed rarely.
 *
 * <p>Typical use: a list of listeners. Notifying (reading) needs no lock, and a listener may even unsubscribe
 * itself while being notified, because each loop walks a snapshot (لقطة متسقة للحالة في لحظة واحدة) of the list.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code CopyOnWriteArrayList}: every write copies the array; reads never lock and never throw ConcurrentModificationException.</li>
 * </ul>
 */
public final class E02CopyOnWriteListeners {
    private final List<Consumer<String>> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<String> listener) {
        listeners.add(listener);
    }

    public void unsubscribe(Consumer<String> listener) {
        listeners.remove(listener);
    }

    /** Sends the event to every listener registered when the loop started. */
    public void publish(String event) {
        for (Consumer<String> l : listeners) {         // snapshot: no ConcurrentModificationException
            l.accept(event);
        }
    }

    public int size() {
        return listeners.size();
    }
}
