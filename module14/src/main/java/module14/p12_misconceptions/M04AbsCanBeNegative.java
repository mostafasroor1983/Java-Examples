package module14.p12_misconceptions;

/**
 * Misconception 4: "Math.abs always returns a non-negative number."
 *
 * <p><b>Why it fails:</b> {@code int} ranges from -2,147,483,648 to 2,147,483,647. The absolute value of
 * {@code Integer.MIN_VALUE} does not fit, so {@code Math.abs(MIN_VALUE)} overflows back to MIN_VALUE (negative).
 * Shard selection {@code Math.abs(key.hashCode()) % shards} then returns a negative index for the (rare) key
 * whose hash is MIN_VALUE: an {@code ArrayIndexOutOfBoundsException} months after release.
 *
 * <p><b>Fix:</b> {@code Math.floorMod(hash, shards)}, which is always in {@code [0, shards)}.
 *
 * <p><b>Takeaway:</b> for bucket/shard indexes use floorMod, never abs + %.
 */
public final class M04AbsCanBeNegative {
    private M04AbsCanBeNegative() {
    }

    /** BAD. */
    public static int badShard(int hash, int shards) {
        return Math.abs(hash) % shards;
    }

    /** GOOD. */
    public static int goodShard(int hash, int shards) {
        return Math.floorMod(hash, shards);
    }
}
