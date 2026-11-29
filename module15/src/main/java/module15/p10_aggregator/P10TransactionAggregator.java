package module15.p10_aggregator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * P10 - Concurrent aggregator: per-merchant count/sum/min/max, computed with a lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) merge of immutable (غير قابل للتغيير بعد الإنشاء) stats.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.divide}: pass a scale and {@code RoundingMode}, otherwise {@code 1/3} throws {@code ArithmeticException}.</li>
 *   <li>{@code RoundingMode.HALF_EVEN}: banker's rounding (تقريب المصرفيين: التعادل يذهب للرقم الزوجي), ties go to the even digit (no upward bias).</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code merge(k, v, fn)}: insert if absent, otherwise combine with the old value; ideal for counting and summing.</li>
 *   <li>{@code getOrDefault(k, d)}: the value, or {@code d} for a missing key (does not store {@code d}).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code reduce(identity, op)}: the identity must be neutral and {@code op} associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) (required for parallel).</li>
 * </ul>
 */
public final class P10TransactionAggregator {
    public record Stats(long count, BigDecimal sum, BigDecimal min, BigDecimal max) {
        public static Stats of(BigDecimal v) {
            return new Stats(1, v, v, v);
        }

        public Stats merge(Stats o) {
            return new Stats(count + o.count, sum.add(o.sum), min.min(o.min), max.max(o.max));
        }

        public BigDecimal average() {
            return count == 0 ? BigDecimal.ZERO : sum.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_EVEN);
        }
    }

    private final ConcurrentHashMap<String, Stats> byMerchant = new ConcurrentHashMap<>();

    public void record(String merchantId, BigDecimal amount) {
        if (amount == null || amount.signum() < 0) throw new IllegalArgumentException("amount must be >= 0");
        byMerchant.merge(merchantId, Stats.of(amount), Stats::merge);
    }

    public Stats stats(String merchantId) {
        return byMerchant.getOrDefault(merchantId, new Stats(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
    }

    public Map<String, Stats> snapshot() {
        return new TreeMap<>(byMerchant);
    }

    public Stats overall() {
        return byMerchant.values().stream().reduce(Stats::merge).orElse(stats("none"));
    }
}
