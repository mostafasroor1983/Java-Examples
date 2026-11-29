package module01.p12_practice;

import java.time.Clock;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Exercise 2 (DIP + ISP) - notification router. Reference solution.
 *
 * <p>Payment notifications go out through channels the router only knows by a small interface. Each customer has a
 * preferred channel order; during quiet hours (22:00-07:00) intrusive channels (SMS, push) are skipped; if a channel
 * fails, the next one is tried. Time comes from an injected {@link Clock}, channels are injected, so the router is
 * fully unit-testable without a phone or a mail server.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code Clock}: an injectable time source; pass a fixed clock in tests instead of calling {@code now()} directly.</li>
 * </ul>
 */
public final class Exercise2NotificationRouter {
    private Exercise2NotificationRouter() {
    }

    /** Narrow role interface (ISP): the router needs nothing else from a channel. */
    public interface Channel {
        String name();

        boolean intrusive();

        /** @return true if delivered; false (or an exception) if delivery failed */
        boolean send(String customerId, String message);
    }

    public static final class Router {
        private static final LocalTime QUIET_START = LocalTime.of(22, 0);
        private static final LocalTime QUIET_END = LocalTime.of(7, 0);

        private final Map<String, Channel> channels;
        private final Map<String, List<String>> preferences;
        private final List<String> defaultOrder;
        private final Clock clock;

        public Router(List<Channel> channels, Map<String, List<String>> preferences, List<String> defaultOrder, Clock clock) {
            this.channels = channels.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(Channel::name, c -> c));
            this.preferences = Map.copyOf(preferences);
            this.defaultOrder = List.copyOf(defaultOrder);
            this.clock = Objects.requireNonNull(clock);
        }

        boolean quietHours() {
            LocalTime now = LocalTime.now(clock);
            return !now.isBefore(QUIET_START) || now.isBefore(QUIET_END);
        }

        /** @return the channel that delivered the message, or empty if none could. */
        public Optional<String> notify(String customerId, String message) {
            boolean quiet = quietHours();
            for (String name : preferences.getOrDefault(customerId, defaultOrder)) {
                Channel c = channels.get(name);
                if (c == null || (quiet && c.intrusive())) continue;
                try {
                    if (c.send(customerId, message)) return Optional.of(name);
                } catch (RuntimeException e) {
                    // fall through to the next channel; a real router would also record a metric
                }
            }
            return Optional.empty();
        }
    }
}
