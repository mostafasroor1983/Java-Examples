package module14.p12_misconceptions;

/**
 * Misconception 1: "== on Integer/Long compares the numbers."
 *
 * <p><b>Why it fails:</b> {@code ==} on boxed types compares object references. Values -128..127 are cached,
 * so tests with small numbers pass; with real amounts ({@code 1000}) two equal values are different objects and
 * the comparison is false. A limit check "spent == limit" silently never triggers.
 *
 * <p><b>Fix:</b> {@code equals}, or unbox to primitives ({@code long}) before comparing.
 *
 * <p><b>Takeaway:</b> never use {@code ==} on wrapper types.
 */
public final class M01BoxedEquality {
    private M01BoxedEquality() {
    }

    /** BAD. */
    public static boolean badLimitReached(Long spent, Long limit) {
        return spent == limit;
    }

    /** GOOD. */
    public static boolean goodLimitReached(Long spent, Long limit) {
        return spent.longValue() == limit.longValue();
    }
}
