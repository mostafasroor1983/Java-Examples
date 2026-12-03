package module04.p01_basics;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple example 6: a thread-safe (آمن عند الاستخدام من عدة خيوط معاً) Set from {@link ConcurrentHashMap#newKeySet()}.
 *
 * <p>{@code add} returns {@code false} if the element was already there, atomically. That makes it a one-line
 * "process each event only once" check, even when the same event arrives on several threads at once.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ConcurrentHashMap.newKeySet()}: a thread-safe {@code Set}.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class E06ConcurrentSetDedup {
    private final Set<String> processed = ConcurrentHashMap.newKeySet();

    /** @return true for the first caller with this event id, false for every duplicate */
    public boolean firstTime(String eventId) {
        return processed.add(eventId);
    }

    public int size() {
        return processed.size();
    }
}
