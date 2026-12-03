package module05.p11_misconceptions;

import java.util.HashMap;
import java.util.Map;

/**
 * Misconception 3: "An (T) cast checks the type."
 *
 * <p><b>Why it fails:</b> because of erasure (محو الأنواع: معاملات النوع تختفي وقت التشغيل), {@code (T) value} compiles to "cast to Object": it checks
 * nothing. The wrong object travels on, and the {@code ClassCastException} happens in the caller, on a line
 * that has no cast in it. If the caller stores it in an {@code Object} or passes it to {@code String.valueOf},
 * it may never fail at all and just produce wrong output.
 *
 * <p><b>Fix:</b> pass a {@code Class<T>} token and use {@code type.cast(value)}: a real runtime check with a
 * clear message, at the right place.
 *
 * <p><b>Takeaway:</b> {@code @SuppressWarnings("unchecked")} is a promise you must prove; a class token turns
 * the promise into a check.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Class.cast(obj)}: checked cast; throws {@code ClassCastException} naming both types.</li>
 * </ul>
 */
public final class M03UncheckedCast {
    private M03UncheckedCast() {
    }

    /** BAD: unchecked cast. */
    public static final class BadSettings {
        private final Map<String, Object> values = new HashMap<>();

        public void put(String key, Object value) {
            values.put(key, value);
        }

        @SuppressWarnings("unchecked")
        public <T> T get(String key) {
            return (T) values.get(key);    // erased: no check happens here
        }
    }

    /** GOOD: checked through a class token. */
    public static final class GoodSettings {
        private final Map<String, Object> values = new HashMap<>();

        public void put(String key, Object value) {
            values.put(key, value);
        }

        public <T> T get(String key, Class<T> type) {
            return type.cast(values.get(key));
        }
    }
}
