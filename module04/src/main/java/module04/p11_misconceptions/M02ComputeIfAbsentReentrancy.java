package module04.p11_misconceptions;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Misconception 2: "{@code computeIfAbsent} is a free, lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) cache loader;
 * I can do anything inside it."
 *
 * <p><b>Reality:</b> the mapping function runs while CHM holds the lock of the key's <em>bin</em> (bucket (خانة في جدول التجزئة)). So:
 * <ul>
 *   <li>Calling back into the same map from the function (e.g. computing a cross rate from its legs) throws
 *   {@code IllegalStateException: Recursive update} when the inner key lands in the same bin. Whether it lands
 *   there depends on hash codes and table size: it passes in dev and fails in production with more keys.</li>
 *   <li>A slow or blocking loader (HTTP, DB) blocks every other writer whose key hashes to that bin, even for
 *   different keys, and all callers of that key wait.</li>
 * </ul>
 *
 * <p><b>Fix:</b> keep the mapping function short, pure and non-reentrant. Resolve dependencies first, outside
 * the map operation, then publish with {@code putIfAbsent}. For expensive loads, memoize (حفظ نتيجة الحساب لإعادة استخدامها) a
 * {@code CompletableFuture} so the lock is held only to install the future (بحيث يُمسَك القفل فقط لتثبيت الـ Future (وليس أثناء تنفيذ المهمة نفسها)) (see {@code p07_cache.FxRateCache}).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code computeIfAbsent(k, f)}: creates and stores a value only if the key is missing (cache / multimap idiom).</li>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 * </ul>
 */
public final class M02ComputeIfAbsentReentrancy {
    private M02ComputeIfAbsentReentrancy() {}

    private static final int SCALE = 10;

    /** BAD: derived rates are computed by calling back into the cache from inside computeIfAbsent. */
    public static final class BadRateCache {
        private final Map<String, BigDecimal> cache = new ConcurrentHashMap<>();
        private final Map<String, List<String>> legs;
        private final Function<String, BigDecimal> source;

        public BadRateCache(Map<String, List<String>> legs, Function<String, BigDecimal> source) {
            this.legs = Map.copyOf(legs);
            this.source = source;
        }

        public BigDecimal rate(String pair) {
            return cache.computeIfAbsent(pair, keyPair -> legs.containsKey(keyPair)
                    ? multiply(legs.get(keyPair).stream().map(this::rate).toList()) // re-entrant: same map, same lock path
                    : source.apply(keyPair));
        }
    }

    /** GOOD: dependencies resolved outside any map lock; the map operation itself is trivial. */
    public static final class GoodRateCache {
        private final Map<String, BigDecimal> cache = new ConcurrentHashMap<>();
        private final Map<String, List<String>> legs;
        private final Function<String, BigDecimal> source;

        public GoodRateCache(Map<String, List<String>> legs, Function<String, BigDecimal> source) {
            this.legs = Map.copyOf(legs);
            this.source = source;
        }

        public BigDecimal rate(String pair) {
            BigDecimal cached = cache.get(pair);
            if (cached != null) {
                return cached;
            }
            BigDecimal value = legs.containsKey(pair)
                    ? multiply(legs.get(pair).stream().map(this::rate).toList()) // no lock held here
                    : source.apply(pair);
            BigDecimal raced = cache.putIfAbsent(pair, value); // publish; first writer wins
            return raced != null ? raced : value;              // two racing loads are harmless: pure and equal
        }
    }

    private static BigDecimal multiply(List<BigDecimal> factors) {
        BigDecimal r = BigDecimal.ONE;
        for (BigDecimal f : factors) {
            r = r.multiply(f);
        }
        return r.setScale(SCALE, RoundingMode.HALF_EVEN);
    }
}
