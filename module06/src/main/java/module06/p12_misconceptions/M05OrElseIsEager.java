package module06.p12_misconceptions;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Misconception 5: "orElse(fallback (بديل احتياطي عند الفشل)()) only calls fallback() when the Optional is empty."
 *
 * <p><b>Why it fails:</b> {@code orElse} takes a VALUE, so Java evaluates the argument before the call, every
 * time. If the fallback is a remote FX-rate call, you pay for it (latency (زمن الاستجابة), rate limits, cost) on every cache hit.
 *
 * <p><b>Fix:</b> {@code orElseGet(() -> fallback())} takes a {@code Supplier} and calls it only when empty.
 *
 * <p><b>Takeaway:</b> {@code orElse} for constants, {@code orElseGet} for anything that does work.
 */
public final class M05OrElseIsEager {
    private M05OrElseIsEager() {
    }

    public static final class RateService {
        private final Map<String, String> cache;
        private final AtomicInteger remoteCalls = new AtomicInteger();

        public RateService(Map<String, String> cache) {
            this.cache = cache;
        }

        private String remoteRate(String pair) {
            remoteCalls.incrementAndGet();
            return "1.0000";
        }

        /** BAD. */
        public String badRate(String pair) {
            return Optional.ofNullable(cache.get(pair)).orElse(remoteRate(pair));
        }

        /** GOOD. */
        public String goodRate(String pair) {
            return Optional.ofNullable(cache.get(pair)).orElseGet(() -> remoteRate(pair));
        }

        public int remoteCalls() {
            return remoteCalls.get();
        }
    }
}
