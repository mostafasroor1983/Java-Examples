package module04.p11_misconceptions;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Misconception 3: "{@code map.size()} tells me how many entries there are, so I can enforce a limit with it."
 *
 * <p><b>Reality:</b> {@code ConcurrentHashMap.size()} sums striped counter (تقسيم القفل/العداد إلى شرائح لتقليل التنافس) cells (like {@code LongAdder}) and is
 * only an <em>estimate</em> while other threads write. Even if it were exact, "check size, then put" is a
 * check-then-act: N threads can all see {@code size < limit} and all insert. A per-customer "max 5 open orders"
 * or "max 3 pending payouts (صرف مبلغ إلى المستفيد)" rule is silently exceeded under load.
 *
 * <p><b>Fix:</b> reserve capacity atomically BEFORE inserting (CAS loop on an {@link AtomicInteger}, or a
 * {@code Semaphore}), and release it on removal or if the insert does not happen.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code putIfAbsent(k, v)}: inserts only if absent; returns the existing value, or {@code null} if it inserted.</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code compareAndSet(expected, new)}: updates only if the value is still {@code expected}; retry (إعادة المحاولة) in a loop (CAS).</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */
public final class M03SizeAsLimit {
    private M03SizeAsLimit() {
    }

    /** BAD: limit checked with size(), then insert. */
    public static final class BadOpenOrders {
        private final Map<String, String> orders = new ConcurrentHashMap<>();
        private final int limit;

        public BadOpenOrders(int limit) {
            this.limit = limit;
        }

        public boolean place(String orderId, Runnable betweenCheckAndAct) {
            if (orders.size() >= limit) {
                return false;
            }

            betweenCheckAndAct.run();    // 2 threads might come to here with limit and both increase size
            return orders.putIfAbsent(orderId, "OPEN") == null;
        }

        public int open() {
            return orders.size();
        }
    }

    /** GOOD: a slot is reserved with CAS first; only the reservation holder may insert. */
    public static final class GoodOpenOrders {
        private final Map<String, String> orders = new ConcurrentHashMap<>();
        private final AtomicInteger reserved = new AtomicInteger();
        private final int limit;

        public GoodOpenOrders(int limit) {
            this.limit = limit;
        }

        public boolean place(String orderId, Runnable afterReservation) {
            int current;
            // reserved.incrementAndGet(); will not work because will accept both orders
            do {
                current = reserved.get();
                if (current >= limit) {
                    return false;                     // no slot: reject without touching the map
                }
            } while (!reserved.compareAndSet(current, current + 1));

            afterReservation.run();

            if (orders.putIfAbsent(orderId, "OPEN") != null) {
                reserved.decrementAndGet();           // duplicate id: give the slot back
                return false;
            }
            return true;
        }

        public void close(String orderId) {
            if (orders.remove(orderId) != null) {
                reserved.decrementAndGet();
            }
        }

        public int open() {
            return orders.size();
        }
    }
}
