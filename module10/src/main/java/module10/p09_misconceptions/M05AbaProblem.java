package module10.p09_misconceptions;

import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicStampedReference;

/**
 * Misconception 5: "If CAS succeeds, nothing changed since I read the value."
 *
 * <p><b>Why it fails:</b> CAS only checks that the reference is the same NOW. It may have changed A → B → A
 * in between (the ABA problem (مشكلة ABA: تتغير القيمة ثم تعود فيظن CAS أنها لم تتغير)). In a lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) stack: thread 1 reads top = A (next = B) and is paused; thread 2
 * pops A, pops B, pushes A back. Thread 1's {@code CAS(top, A, B)} succeeds and puts the already-removed B
 * back on top: a job is processed twice.
 *
 * <p><b>Fix:</b> add a version: {@code AtomicStampedReference} compares the reference AND a stamp that is
 * incremented on every change, so A(v1) is not A(v3).
 *
 * <p><b>Takeaway:</b> when references can be reused, "same reference" is not "unchanged"; version it.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code AtomicStampedReference.get(int[] stampHolder)}: returns the reference and writes the stamp into the array.</li>
 *   <li>{@code compareAndSet(expRef, newRef, expStamp, newStamp)}: succeeds only if both reference and stamp match.</li>
 * </ul>
 */
public final class M05AbaProblem {
    private M05AbaProblem() {
    }

    public record Node(String job, Node next) {
    }

    /** BAD: plain reference CAS. */
    public static final class BadStack {
        public final AtomicReference<Node> top = new AtomicReference<>();

        public void push(Node n) {
            top.set(n);
        }

        /** Pops, but lets "another thread" run between reading and CAS. */
        public String pop(Runnable pausedHere) {
            Node old = top.get();
            Node next = old.next();
            pausedHere.run();
            return top.compareAndSet(old, next) ? old.job() : null;
        }
    }

    /** GOOD: reference + stamp. */
    public static final class GoodStack {
        public final AtomicStampedReference<Node> top = new AtomicStampedReference<>(null, 0);

        public void set(Node n) {
            int[] stamp = new int[1];
            Node cur = top.get(stamp);
            top.compareAndSet(cur, n, stamp[0], stamp[0] + 1);
        }

        public String pop(Runnable pausedHere) {
            int[] stamp = new int[1];
            Node old = top.get(stamp);
            Node next = old.next();
            pausedHere.run();
            return top.compareAndSet(old, next, stamp[0], stamp[0] + 1) ? old.job() : null;
        }
    }
}
