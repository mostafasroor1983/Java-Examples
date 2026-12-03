package module04.p11_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Misconception 8: "Once a worker has taken an item from the queue, the item is handled."
 *
 * <p><b>Reality:</b> {@code take()} removes the item before any work is done. If processing throws, the worker
 * thread dies, or the pod is killed, the item is gone: an in-memory queue gives at-most-once (مرة واحدة على الأكثر، وقد يضيع) delivery. The
 * payment was accepted (the client got 202) and is never executed, and nothing records that it is missing.
 *
 * <p><b>Fix:</b> separate "delivered" from "done", as SQS visibility timeouts (مهلة زمنية قصوى) and Kafka offsets do. A taken item
 * moves to an in-flight table with a deadline (موعد نهائي مطلق لإنهاء العملية); {@code ack} removes it; a failure or an expired deadline puts it
 * back. That gives at-least-once (مرة واحدة على الأقل، وقد يتكرر) delivery, so processing must be idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) (dedupe (إزالة التكرار) by payment id). Across
 * process restarts, an in-memory queue is never enough: persist first (outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل), durable broker).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code BlockingQueue}: {@code put()} blocks when full, {@code take()} blocks when empty, which gives natural backpressure (ضغط عكسي: إبطاء المنتج عندما يتأخر المستهلك).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 * </ul>
 */
public final class M08TakeIsNotProcessed {
    private M08TakeIsNotProcessed() {
    }

    /** BAD: an exception after take() loses the item. */
    public static final class BadWorker {
        private final BlockingQueue<String> queue = new LinkedBlockingQueue<>();
        private final List<String> done = new ArrayList<>();

        public void submit(String id) {
            queue.add(id);
        }

        /** Processes one item; a failure propagates (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط) and the item is already gone from the queue. */
        public void processOne(Consumer<String> handler) {
            String id = queue.poll();
            if (id == null) {
                return;
            }
            handler.accept(id);                        // throws -> item lost
            done.add(id);
        }

        public int queued() {
            return queue.size();
        }

        public List<String> done() {
            return List.copyOf(done);
        }
    }

    /** GOOD: delivery with acknowledgement and a visibility timeout (at-least-once). Single-JVM illustration. */
    public static final class AckingWorkQueue {
        private final BlockingQueue<String> ready = new LinkedBlockingQueue<>();
        private final Map<String, Long> inFlightUntil = new ConcurrentHashMap<>();
        private final long visibilityMillis;
        private final LongSupplier clock;

        public AckingWorkQueue(long visibilityMillis, LongSupplier clock) {
            this.visibilityMillis = visibilityMillis;
            this.clock = clock;
        }

        public void submit(String id) {
            ready.add(id);
        }

        /** Hands out an item and starts its visibility timeout. Returns null if nothing is ready. */
        public String poll() {
            String id = ready.poll();
            if (id != null) {
                inFlightUntil.put(id, clock.getAsLong() + visibilityMillis);
            }
            return id;
        }

        public void ack(String id) {
            inFlightUntil.remove(id);
        }

        /** Processing failed: make the item visible again immediately. */
        public void nack(String id) {
            if (inFlightUntil.remove(id) != null) {
                ready.add(id);
            }
        }

        /** Called periodically: a worker that died without ack/nack loses its items back to the queue. */
        public int requeueExpired() {
            long now = clock.getAsLong();
            List<String> expired = new ArrayList<>();
            inFlightUntil.forEach((id, until) -> {
                if (until <= now) {
                    expired.add(id);
                }
            });
            int n = 0;
            for (String id : expired) {
                if (inFlightUntil.remove(id) != null) { // remove-then-requeue once, even if two reapers run
                    ready.add(id);
                    n++;
                }
            }
            return n;
        }

        /** Convenience: process one item with automatic ack on success and nack on failure. */
        public boolean processOne(Consumer<String> handler) {
            String id = poll();
            if (id == null) {
                return false;
            }
            try {
                handler.accept(id);
                ack(id);
                return true;
            } catch (RuntimeException e) {
                nack(id);
                return false;
            }
        }

        public int ready() {
            return ready.size();
        }

        public int inFlight() {
            return inFlightUntil.size();
        }
    }
}
