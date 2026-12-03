package module07.p10_misconceptions;

/**
 * Misconception 3: "A pattern switch handles null in the default branch."
 *
 * <p><b>Why it fails:</b> for backwards compatibility, a switch throws {@code NullPointerException} on a
 * {@code null} selector unless it has an explicit {@code case null}. {@code default} does NOT match null.
 * A message parser that gets an absent field crashes instead of returning "missing".
 *
 * <p><b>Fix:</b> add {@code case null ->} (optionally combined: {@code case null, default ->}).
 *
 * <p><b>Takeaway:</b> decide what null means; the switch will not guess for you.
 */
public final class M03SwitchOnNull {
    private M03SwitchOnNull() {
    }

    /** BAD. */
    public static String badDescribe(Object field) {
        return switch (field) {
            case String s -> "text:" + s;
            case Integer i -> "number:" + i;
            default -> "other";
        };
    }

    /** GOOD. */
    public static String goodDescribe(Object field) {
        return switch (field) {
            case null -> "missing";
            case String s -> "text:" + s;
            case Integer i -> "number:" + i;
            default -> "other";
        };
    }
}
