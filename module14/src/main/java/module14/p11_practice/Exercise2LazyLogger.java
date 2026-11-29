package module14.p11_practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Exercise 2 (avoid hidden allocation on hot paths) - lazy log messages. Reference solution.
 *
 * <p>{@code log.debug("auth " + request + " risk=" + score)} builds the string (and calls {@code toString()}, maybe
 * expensive or even sensitive) on EVERY authorisation, even when DEBUG is off in production. Passing a
 * {@link Supplier} defers the work until the level is actually enabled. This mirrors SLF4J's parameterised logging and
 * {@code System.Logger}'s {@code log(Level, Supplier<String>)}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class Exercise2LazyLogger {
    public enum Level { DEBUG, INFO, WARN, ERROR }

    private final Level threshold;
    private final List<String> sink = new ArrayList<>(); // stands in for an appender

    public Exercise2LazyLogger(Level threshold) {
        this.threshold = Objects.requireNonNull(threshold);
    }

    public boolean isEnabled(Level level) {
        return level.compareTo(threshold) >= 0;
    }

    /** Eager (فوري: يُحسب مباشرة لا عند الحاجة): the caller has already built the message. */
    public void log(Level level, String message) {
        if (isEnabled(level)) sink.add(level + " " + message);
    }

    /** Lazy: the message is built only if the level is enabled. */
    public void log(Level level, Supplier<String> message) {
        if (isEnabled(level)) sink.add(level + " " + message.get());
    }

    public List<String> lines() {
        return List.copyOf(sink);
    }
}
