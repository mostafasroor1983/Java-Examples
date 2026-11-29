package module02.p10_exercise2;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Builder for {@link ConfigHolderV2}: the fixed version of {@link ConfigHolder}.
 *
 * <p>Fixes compared with the first attempt:
 * <ul>
 *   <li><b>No static state.</b> Each builder owns its own map. A {@code static} field was shared by every call,
 *   so an invalid call silently returned the previous call's holder (test-order dependent).</li>
 *   <li><b>Validation happens in {@link #build()}</b>, after all params are set, and it <b>throws</b>
 *   {@link IllegalArgumentException} instead of returning {@code null} or a stale object.</li>
 *   <li><b>Parse once</b>, and turn {@link NumberFormatException} into a clear validation error.</li>
 *   <li><b>Defensive copy (نسخة دفاعية تمنع التعديل من الخارج).</b> The holder copies the map with {@link Map#copyOf}, so later changes to the
 *   caller's map (or the builder) cannot leak in.</li>
 * </ul>
 *
 * <pre>{@code
 * ConfigHolderV2 cfg = new ConfigHolderBuilder()
 *         .param(ConfigHolderBuilder.FX_SPREAD_BPS, "25")
 *         .build();
 * }</pre>
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class ConfigHolderBuilder {

    public static final String FX_SPREAD_BPS = "fx.spread.bps";
    static final int MIN_SPREAD_BPS = 0;
    static final int MAX_SPREAD_BPS = 1_000;

    private final Map<String, String> settings = new HashMap<>();

    /** Convenience entry point: a new builder pre-filled with {@code params}. */
    public static ConfigHolderBuilder withParams(Map<String, String> params) {
        return new ConfigHolderBuilder().params(params);
    }

    public ConfigHolderBuilder param(String key, String value) {
        settings.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
        return this;
    }

    public ConfigHolderBuilder params(Map<String, String> params) {
        Objects.requireNonNull(params, "params").forEach(this::param);
        return this;
    }

    /**
     * Validates and builds an immutable holder.
     *
     * @throws IllegalArgumentException if {@value #FX_SPREAD_BPS} is missing, not an integer, or outside 0..1000
     */
    public ConfigHolderV2 build() {
        String raw = settings.get(FX_SPREAD_BPS);
        if (raw == null) {
            throw new IllegalArgumentException(FX_SPREAD_BPS + " is required");
        }
        int bps;
        try {
            bps = Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(FX_SPREAD_BPS + " must be an integer, was '" + raw + "'", e);
        }
        if (bps < MIN_SPREAD_BPS || bps > MAX_SPREAD_BPS) {
            throw new IllegalArgumentException(
                    FX_SPREAD_BPS + " must be in " + MIN_SPREAD_BPS + ".." + MAX_SPREAD_BPS + ", was " + bps);
        }
        return new ConfigHolderV2(settings);
    }

    /** Immutable, validated configuration. Only {@link ConfigHolderBuilder} can create it. */
    public static final class ConfigHolderV2 {
        private final Map<String, String> settings;

        private ConfigHolderV2(Map<String, String> settings) {
            this.settings = Map.copyOf(settings); // copy in: no alias to the builder's or caller's map
        }

        /** Already immutable (Map.copyOf), so it is safe to return directly. */
        public Map<String, String> getSettingsView() {
            return settings;
        }

        public int spreadBps() {
            return Integer.parseInt(settings.get(FX_SPREAD_BPS).trim());
        }

        public static ConfigHolderV2 defaults() {
            return new ConfigHolderBuilder().param(FX_SPREAD_BPS, "25").build();
        }
    }
}
