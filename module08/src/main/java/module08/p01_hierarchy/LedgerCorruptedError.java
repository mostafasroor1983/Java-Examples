package module08.p01_hierarchy;

/**
 * An Error, not an Exception: the ledger (دفتر الأستاذ: السجل المحاسبي للقيود) invariant (ثابت يجب أن يبقى صحيحاً دائماً) (debits (قيد خصم من الحساب) == credits) is broken.
 * Nothing in the request path should catch this; let the process fail fast and page someone.
 */
public final class LedgerCorruptedError extends Error {
    public LedgerCorruptedError(String message) {
        super(message);
    }
}
