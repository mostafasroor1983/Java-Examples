package module15.p19_misconceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Misconception 4: "Save to the database, then publish the event: if both lines run, we are consistent."
 *
 * <p><b>Why it fails:</b> the two writes are not atomic. If the process crashes or the broker is down between
 * them, the payment is stored but the "PaymentCreated" event is never sent: the ledger (دفتر الأستاذ: السجل المحاسبي للقيود) never posts it and the
 * customer never gets a notification. Publishing first has the opposite problem (event for a payment that was
 * never saved).
 *
 * <p><b>Fix:</b> transactional outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل): write the payment AND an outbox row in the SAME database transaction.
 * A relay publishes outbox rows afterwards and retries (إعادة المحاولة) until the broker acknowledges (at-least-once (مرة واحدة على الأقل، وقد يتكرر) delivery,
 * so consumers must be idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة)).
 *
 * <p><b>Takeaway:</b> one transaction, one system; get the event out from there.
 */
public final class M04DualWrite {
    private M04DualWrite() {
    }

    /** A tiny "database" whose transaction commits a list of rows atomically. */
    public static final class Database {
        public final List<String> payments = new ArrayList<>();
        public final List<String> outbox = new ArrayList<>();

        public void commit(List<String> newPayments, List<String> newOutbox) {
            payments.addAll(newPayments);   // both lists change together, or neither
            outbox.addAll(newOutbox);
        }
    }

    /** BAD: DB write, then broker publish. */
    public static void badCreate(Database db, Consumer<String> broker, String paymentId) {
        db.commit(List.of(paymentId), List.of());
        broker.accept("PaymentCreated:" + paymentId);   // broker down -> event lost forever
    }

    /** GOOD: payment + outbox row in one transaction. */
    public static void goodCreate(Database db, String paymentId) {
        db.commit(List.of(paymentId), List.of("PaymentCreated:" + paymentId));
    }

    /** The relay: publishes and removes rows; a failure leaves them for the next run. */
    public static int relay(Database db, Consumer<String> broker) {
        int sent = 0;
        while (!db.outbox.isEmpty()) {
            broker.accept(db.outbox.get(0));   // throws -> row stays, retried next run
            db.outbox.remove(0);
            sent++;
        }
        return sent;
    }
}
