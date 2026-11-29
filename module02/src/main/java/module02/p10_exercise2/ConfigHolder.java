package module02.p10_exercise2;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * BAD: "immutable (غير قابل للتغيير بعد الإنشاء)" config that leaks. The constructor keeps the caller's map, the getter returns
 * the internal map, and unmodifiableMap is only a view - the caller still holds the backing map.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Collections.unmodifiableX}: a read-only view; changes to the original still show through.</li>
 * </ul>
 */
public class ConfigHolder {
    private final Map<String, String> settings;

    public ConfigHolder(Map<String, String> settings) {
        this.settings = settings; // alias to caller's mutable (قابل للتغيير بعد الإنشاء) map
    }

    public Map<String, String> getSettings() {
        return settings; // exposes internals
    }

    public Map<String, String> getSettingsView() {
        return Collections.unmodifiableMap(settings); // still tracks the caller's mutations
    }

    public static ConfigHolder defaults() {
        Map<String, String> m = new HashMap<>();
        m.put("fx.spread.bps", "25");
        return new ConfigHolder(m);
    }
}
