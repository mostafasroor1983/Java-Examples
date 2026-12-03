package module04.p02_races;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LostUpdateDemoTest {
    private static final int THREADS = 8, ITERATIONS = 1_000_000;

    @Test
    void unsafeAndCompoundVariantsCannotExceedExpected() throws Exception {
        long expected = (long) THREADS * ITERATIONS;
        System.out.println("expected: " + expected);

        long actualRunUnsafe = LostUpdateDemo.runUnsafe(THREADS, ITERATIONS);
        System.out.println("actualRunUnsafe: " + actualRunUnsafe);
        assertTrue(actualRunUnsafe <= expected);

        long actaulRunCompoundOnChm = LostUpdateDemo.runCompoundOnChm(THREADS, ITERATIONS);
        System.out.println("actaulRunCompoundOnChm: " + actaulRunCompoundOnChm);
        assertTrue(actaulRunCompoundOnChm <= expected);
    }

    @Test
    void mergeAndLongAdderAndAtomicLongAreExact() throws Exception {
        long expected = (long) THREADS * ITERATIONS;
        assertEquals(expected, LostUpdateDemo.runMerge(THREADS, ITERATIONS));
        assertEquals(expected, LostUpdateDemo.runLongAdder(THREADS, ITERATIONS));
        assertEquals(expected, LostUpdateDemo.runAtomicLong(THREADS, ITERATIONS));
    }
}
