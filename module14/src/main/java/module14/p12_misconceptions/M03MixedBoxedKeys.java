package module14.p12_misconceptions;

import java.util.Map;

/**
 * Misconception 3: "map.get(42) finds the entry stored under 42L."
 *
 * <p><b>Why it fails:</b> {@code Map.get} takes an {@code Object}. An {@code int} argument is boxed to
 * {@code Integer}, and {@code Integer.valueOf(42).equals(Long.valueOf(42))} is false (different classes). The
 * lookup compiles, runs, and returns {@code null}: the account "does not exist".
 *
 * <p><b>Fix:</b> use the key type exactly ({@code 42L}, or a {@code long} variable), or better, a dedicated
 * key type ({@code AccountId}) so the mismatch cannot compile.
 *
 * <p><b>Takeaway:</b> numeric keys of different box types never match; typed ids prevent it.
 */
public final class M03MixedBoxedKeys {
    private M03MixedBoxedKeys() {
    }

    /** BAD: int id against Long keys. */
    public static String badFind(Map<Long, String> owners, int accountId) {
        return owners.get(accountId);
    }

    /** GOOD: widen to long first. */
    public static String goodFind(Map<Long, String> owners, int accountId) {
        return owners.get((long) accountId);
    }

    /** Best: a key type that cannot be confused with Integer. */
    public record AccountId(long value) {
    }
}
