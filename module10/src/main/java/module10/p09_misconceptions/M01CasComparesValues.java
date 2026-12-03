package module10.p09_misconceptions;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Misconception 1: "AtomicReference.compareAndSet compares values like equals."
 *
 * <p><b>Why it fails:</b> CAS compares REFERENCES ({@code ==}). {@code Long.valueOf(1000)} creates a new object
 * each time (only -128..127 are cached), so {@code compareAndSet(1000L, 1001L)} compares two different
 * {@code Long} objects and fails although the numbers are equal. The update loop then spins or gives up.
 *
 * <p><b>Fix:</b> use {@code AtomicLong} for numbers, or pass the exact object you read from {@code get()} as the
 * expected value (that is what {@code updateAndGet} does internally).
 *
 * <p><b>Takeaway:</b> CAS asks "is it still the same object?", not "is it an equal value?".
 */
public final class M01CasComparesValues {
    private M01CasComparesValues() {
    }

    /** BAD: expected value is a freshly boxed Long. */
    public static boolean badBumpVersion(AtomicReference<Long> version, long expected) {
        return version.compareAndSet(expected, expected + 1);
    }

    /** GOOD: primitive CAS. */
    public static boolean goodBumpVersion(AtomicLong version, long expected) {
        return version.compareAndSet(expected, expected + 1);
    }
}
