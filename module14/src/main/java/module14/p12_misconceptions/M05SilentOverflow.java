package module14.p12_misconceptions;

/**
 * Misconception 5: "Integer overflow (تجاوز السعة الرقمية) throws an exception."
 *
 * <p><b>Why it fails:</b> Java integer arithmetic wraps around silently (two's complement). A daily total in
 * cents stored as {@code int} turns negative after 21,474,836.47, and every limit check passes from then on.
 *
 * <p><b>Fix:</b> {@code long} for money in minor units (أصغر وحدة للعملة مثل السنت), and {@code Math.addExact}/{@code multiplyExact}, which
 * throw {@code ArithmeticException} on overflow.
 *
 * <p><b>Takeaway:</b> in money code, overflow must fail loudly.
 */
public final class M05SilentOverflow {
    private M05SilentOverflow() {
    }

    /** BAD. */
    public static int badAdd(int totalCents, int amountCents) {
        return totalCents + amountCents;
    }

    /** GOOD. */
    public static int goodAdd(int totalCents, int amountCents) {
        return Math.addExact(totalCents, amountCents);
    }
}
