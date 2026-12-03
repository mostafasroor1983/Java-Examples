package module04.p11_misconceptions;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Misconception 6: "CopyOnWriteArrayList is the thread-safe (آمن عند الاستخدام من عدة خيوط معاً) ArrayList: use it whenever several threads share a
 * list."
 *
 * <p><b>Reality:</b>
 * <ul>
 *   <li>Every write copies the whole array: appending n items one by one copies about n squared / 2 references.
 *   100,000 audit-log appends copy roughly 5 billion references and create 100,000 garbage arrays; under load
 *   this shows up as GC pauses, not as a slow method in a profiler.</li>
 *   <li>Iterators are snapshots (لقطة متسقة للحالة في لحظة واحدة): they never see writes made after they were created, and
 *   {@code iterator.remove()} throws {@code UnsupportedOperationException}.</li>
 *   <li>It does not make check-then-act safe: {@code if (!list.contains(x)) list.add(x)} still races and stores
 *   duplicates (a customer subscribed twice gets every notification twice).</li>
 * </ul>
 *
 * <p><b>Fix:</b> use COW only for small, read-mostly data (listeners, routing rules, feature flags (مفتاح لتفعيل ميزة أو إيقافها دون نشر جديد)). Use its
 * atomic {@code addIfAbsent}. For write-heavy logs and queues use {@code ConcurrentLinkedQueue} or a
 * {@code BlockingQueue}; for sets use {@code ConcurrentHashMap.newKeySet()}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code CopyOnWriteArrayList}: every write copies the array; reads never lock and never throw ConcurrentModificationException.</li>
 * </ul>
 */
public final class M06CopyOnWriteMisuse {
    private M06CopyOnWriteMisuse() {
    }

    /** BAD: check-then-act on a COW list. */
    public static final class BadSubscribers {
        private final List<String> subscribers = new CopyOnWriteArrayList<>();

        public void subscribe(String customerId, Runnable betweenCheckAndAct) {
            if (!subscribers.contains(customerId)) {
                betweenCheckAndAct.run();
                subscribers.add(customerId);
            }
        }

        public List<String> all() {
            return List.copyOf(subscribers);
        }
    }

    /** GOOD: addIfAbsent does the check and the add under the list's internal lock. */
    public static final class GoodSubscribers {
        private final CopyOnWriteArrayList<String> subscribers = new CopyOnWriteArrayList<>();

        public boolean subscribe(String customerId, Runnable beforeDecision) {
            beforeDecision.run();
            return subscribers.addIfAbsent(customerId);
        }

        public List<String> all() {
            return List.copyOf(subscribers);
        }
    }

    /** GOOD for write-heavy append-only (إلحاق فقط: لا تعديل ولا حذف) data: O(1) lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) append, no array copies. */
    public static final class AuditTrail {
        private final ConcurrentLinkedQueue<String> events = new ConcurrentLinkedQueue<>();

        public void append(String event) {
            events.add(event);
        }

        /** Note: ConcurrentLinkedQueue.size() is O(n) and only an estimate under concurrency. */
        public List<String> drainSnapshot() {
            return List.copyOf(events);
        }
    }
}
