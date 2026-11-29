package module10.p08_practice;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Exercise 1 (AtomicReference + immutable (غير قابل للتغيير بعد الإنشاء) snapshot (لقطة متسقة للحالة في لحظة واحدة) + optimistic concurrency (قفل متفائل: التحقق من رقم الإصدار عند الحفظ)) - versioned risk configuration.
 * Reference solution.
 *
 * <p>Several admin tools may update the risk limits at the same time. Each writer reads version N, prepares changes and
 * submits "update if still at version N". If another writer got there first, the update is REJECTED (no silent
 * last-writer-wins overwrite), and the caller re-reads and retries (إعادة المحاولة) or shows a conflict. Readers always see one complete,
 * consistent snapshot through a single volatile read.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code compareAndSet(expected, new)}: updates only if the value is still {@code expected}; retry in a loop (CAS).</li>
 * </ul>
 */
public final class Exercise1VersionedConfig {
    public record Snapshot(long version, Map<String, Long> limitsMinor) {
        public Snapshot {
            limitsMinor = Map.copyOf(limitsMinor);
        }
    }

    private final AtomicReference<Snapshot> current;

    public Exercise1VersionedConfig(Map<String, Long> initial) {
        this.current = new AtomicReference<>(new Snapshot(1, initial));
    }

    public Snapshot read() {
        return current.get();
    }

    /**
     * @return the new snapshot if {@code expectedVersion} was still current; empty if someone else updated first.
     */
    public java.util.Optional<Snapshot> update(long expectedVersion, Map<String, Long> newLimits) {
        Objects.requireNonNull(newLimits);
        if (newLimits.values().stream().anyMatch(v -> v < 0)) throw new IllegalArgumentException("limits must be >= 0");
        Snapshot seen = current.get();
        if (seen.version() != expectedVersion) return java.util.Optional.empty();
        Snapshot next = new Snapshot(expectedVersion + 1, newLimits);
        // CAS on the exact snapshot object we validated: fails if any writer swapped it in between
        return current.compareAndSet(seen, next) ? java.util.Optional.of(next) : java.util.Optional.empty();
    }
}
