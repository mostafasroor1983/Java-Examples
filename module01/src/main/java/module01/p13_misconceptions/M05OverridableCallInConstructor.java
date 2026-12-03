package module01.p13_misconceptions;

/**
 * Misconception 5: "Calling an overridable method from a constructor is fine."
 *
 * <p><b>Why it fails:</b> the parent constructor runs BEFORE the subclass's fields are initialised. If it calls
 * a method the subclass overrides, that override sees {@code null}/{@code 0} fields. Here the card processor's
 * {@code describe()} runs while {@code network} is still {@code null}, so the processor is created with the
 * label {@code "card via null"}.
 *
 * <p><b>Fix:</b> constructors call only {@code private}/{@code final} methods, or the subclass passes the value
 * up through the constructor. Alternatively, use a static factory (دالة إنشاء ثابتة بدل المنشئ) that finishes setup after construction.
 *
 * <p><b>Takeaway:</b> an object is not fully built until its constructor returns; do not let it escape or
 * dispatch virtually before then (Effective Java item 19).
 */
public final class M05OverridableCallInConstructor {
    private M05OverridableCallInConstructor() {
    }

    // ---- BAD --------------------------------------------------------------------------------------------
    public abstract static class BadProcessor {
        private final String label;

        protected BadProcessor() {
            this.label = describe();        // virtual call during construction
        }

        protected abstract String describe();

        public String label() {
            return label;
        }
    }

    public static final class BadCardProcessor extends BadProcessor {
        private final String network;

        public BadCardProcessor(String network) {
            super();                        // runs describe() before the next line
            this.network = network;
        }

        @Override
        protected String describe() {
            return "card via " + network;
        }
    }

    // ---- GOOD -------------------------------------------------------------------------------------------
    public abstract static class GoodProcessor {
        private final String label;

        protected GoodProcessor(String label) {
            this.label = label;             // no virtual call: the subclass supplies the finished value
        }

        public String label() {
            return label;
        }
    }

    public static final class GoodCardProcessor extends GoodProcessor {
        public GoodCardProcessor(String network) {
            super("card via " + network);
        }
    }
}
