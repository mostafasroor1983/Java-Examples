package module08.p10_misconceptions;

/**
 * Misconception 2: "A return in finally is a harmless way to always return something."
 *
 * <p><b>Why it fails:</b> if the {@code try} block throws, a {@code return} (or {@code throw}) in
 * {@code finally} replaces the exception: it is discarded without a trace. A failed debit (قيد خصم من الحساب) looks like success.
 *
 * <p><b>Fix:</b> {@code finally} is only for cleanup; never return or throw from it.
 *
 * <p><b>Takeaway:</b> abrupt completion of {@code finally} wins over everything in {@code try}.
 */
public final class M02ReturnInFinally {
    private M02ReturnInFinally() {
    }

    /** BAD. */
    @SuppressWarnings("finally")
    public static String badDebit(Runnable debit) {
        try {
            debit.run();
            return "DEBITED";
        } finally {
            return "DONE";                  // swallows any exception from debit
        }
    }

    /** GOOD: cleanup only. */
    public static String goodDebit(Runnable debit, Runnable releaseLock) {
        try {
            debit.run();
            return "DEBITED";
        } finally {
            releaseLock.run();
        }
    }
}
