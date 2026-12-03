package module07.p10_misconceptions;

/**
 * Misconception 2: "A default branch makes a switch over a sealed type (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً) safer."
 *
 * <p><b>Why it fails:</b> the whole point of {@code sealed} is that the compiler knows every subtype. With a
 * {@code default} branch, adding {@code Chargeback} later still compiles, and chargebacks (استرداد يفرضه بنك حامل البطاقة) silently fall into
 * "IGNORED". Without {@code default}, the switch is checked for exhaustiveness (شمولية: تغطية كل الحالات الممكنة) and every switch that forgets
 * the new case stops compiling.
 *
 * <p><b>Fix:</b> list every permitted subtype and leave out {@code default}.
 *
 * <p><b>Takeaway:</b> with sealed types, a compile error on a new case is a feature.
 */
public final class M02DefaultHidesNewCases {
    private M02DefaultHidesNewCases() {
    }

    public sealed interface CardEvent permits Authorized, Captured, Refunded {
    }

    public record Authorized(String id) implements CardEvent {
    }

    public record Captured(String id) implements CardEvent {
    }

    /** The case that was "added later". */
    public record Refunded(String id) implements CardEvent {
    }

    /** BAD: written when there were two events; Refunded silently becomes IGNORED. */
    public static String badLedgerAction(CardEvent e) {
        return switch (e) {
            case Authorized a -> "HOLD " + a.id();
            case Captured c -> "POST " + c.id();
            default -> "IGNORED";
        };
    }

    /** GOOD: exhaustive; deleting a case below is a compile error. */
    public static String goodLedgerAction(CardEvent e) {
        return switch (e) {
            case Authorized a -> "HOLD " + a.id();
            case Captured c -> "POST " + c.id();
            case Refunded r -> "REVERSE " + r.id();
        };
    }
}
