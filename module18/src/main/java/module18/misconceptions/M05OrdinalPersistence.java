package module18.misconceptions;

/**
 * Misconception 5 (EJ item 35): "ordinal() is a convenient id for storing enums."
 *
 * <p><b>Why it fails:</b> {@code ordinal()} is the position in the declaration. Someone adds {@code PENDING} at
 * the top of the enum (a harmless-looking change), every stored number now means a different status, and all
 * settled payments read back as failed.
 *
 * <p><b>Fix:</b> give each constant an explicit, stable code field and persist that (or the {@code name()}).
 *
 * <p><b>Takeaway:</b> never derive a persisted or external value from {@code ordinal()}.
 */
public final class M05OrdinalPersistence {
    private M05OrdinalPersistence() {
    }

    /** Version 1 of the enum, used when the rows were written. */
    public enum StatusV1 { SETTLED, FAILED }

    /** Version 2: a new constant was inserted at the top. */
    public enum StatusV2 { PENDING, SETTLED, FAILED }

    /** BAD: write with V1's ordinal, read with V2. */
    public static StatusV2 badRoundTrip(StatusV1 written) {
        int stored = written.ordinal();
        return StatusV2.values()[stored];
    }

    /** GOOD: explicit codes that do not depend on declaration order. */
    public enum Status {
        PENDING("P"), SETTLED("S"), FAILED("F");

        private final String code;

        Status(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }

        public static Status fromCode(String code) {
            for (Status s : values()) {
                if (s.code.equals(code)) {
                    return s;
                }
            }
            throw new IllegalArgumentException("unknown status code " + code);
        }
    }
}
