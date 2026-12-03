package module05.p11_misconceptions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Misconception 6: "At runtime, a List&lt;String&gt; knows it holds Strings."
 *
 * <p><b>Why it fails:</b> erasure (محو الأنواع: معاملات النوع تختفي وقت التشغيل) removes type arguments: {@code new ArrayList<String>().getClass()} and
 * {@code new ArrayList<Integer>().getClass()} are the same {@code ArrayList.class}. A registry keyed by
 * {@code value.getClass()} stores "allowed currencies" ({@code List<String>}) and "limits"
 * ({@code List<Integer>}) under the same key, so the second overwrites the first.
 *
 * <p><b>Fix:</b> key by something that carries the meaning and the type: a typed key
 * {@code Key<T>(name, Class<T>)} (the "typesafe heterogeneous container (حاوية تحفظ أنواعاً مختلفة بأمان عبر مفاتيح Class)", EJ item 33).
 *
 * <p><b>Takeaway:</b> if you need the type at runtime, pass it explicitly.
 */
public final class M06ErasedTypeArguments {
    private M06ErasedTypeArguments() {
    }

    /** BAD: keys by runtime class, which has lost the type argument. */
    public static final class BadRegistry {
        private final Map<Class<?>, Object> byType = new HashMap<>();

        public void register(Object value) {
            byType.put(value.getClass(), value);
        }

        public int size() {
            return byType.size();
        }
    }

    /** A key with a name and a type, so different List-valued settings do not collide. */
    public record Key<T>(String name, Class<T> type) {
    }

    /** GOOD. */
    public static final class GoodRegistry {
        private final Map<Key<?>, Object> values = new HashMap<>();

        public <T> void register(Key<T> key, T value) {
            values.put(key, key.type().cast(value));
        }

        public <T> T get(Key<T> key) {
            return key.type().cast(values.get(key));
        }

        public int size() {
            return values.size();
        }
    }

    @SuppressWarnings("unchecked")
    public static final Key<List<String>> CURRENCIES = new Key<>("currencies", (Class<List<String>>) (Class<?>) List.class);
    @SuppressWarnings("unchecked")
    public static final Key<List<Integer>> LIMITS = new Key<>("limits", (Class<List<Integer>>) (Class<?>) List.class);
}
