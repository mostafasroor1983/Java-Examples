package module02.p06_defensive;

import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * A settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) file sent to a clearing (المقاصّة قبل التسوية) house: a list of payment references plus a detached signature.
 *
 * <p>Two immutability (غير قابل للتغيير بعد الإنشاء) traps in one record:
 * <ol>
 *   <li><b>List component</b>: copied with {@code List.copyOf} (also rejects null elements).</li>
 *   <li><b>Array component</b>: records compare arrays by <em>reference</em> and return the internal array from the accessor.
 *   Both are wrong for a value type, so this record clones in and out and overrides
 *   equals/hashCode/toString with {@link Arrays} methods.</li>
 * </ol>
 * {@link Instant} is already immutable, so no copy is needed (unlike {@code java.util.Date}).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code Arrays.copyOf}/{@code clone()}: shallow copies (نسخ سطحي: الكائنات الداخلية مشتركة); the usual way to defensively copy arrays.</li>
 *   <li>{@code HexFormat} (Java 17): convert bytes to and from hex strings.</li>
 *   <li>{@code Objects.hash(...)}: easy {@code hashCode}; allocates an array on every call.</li>
 * </ul>
 */
public record SignedSettlementBatch(String batchId, List<String> paymentRefs, Instant cutOff, byte[] signature) {
    public SignedSettlementBatch {
        Objects.requireNonNull(batchId, "batchId");
        Objects.requireNonNull(cutOff, "cutOff");
        Objects.requireNonNull(signature, "signature");
        paymentRefs = List.copyOf(paymentRefs);
        if (paymentRefs.isEmpty()) throw new IllegalArgumentException("a batch needs at least one payment");
        if (paymentRefs.stream().distinct().count() != paymentRefs.size()) {
            throw new IllegalArgumentException("duplicate payment reference in batch " + batchId);
        }
        signature = signature.clone(); // copy in: the caller's array can no longer change our state
    }

    /** Copy out: callers cannot tamper with the signature through the accessor. */
    @Override
    public byte[] signature() {
        return signature.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SignedSettlementBatch b
                && batchId.equals(b.batchId)
                && paymentRefs.equals(b.paymentRefs)
                && cutOff.equals(b.cutOff)
                && Arrays.equals(signature, b.signature);
    }

    @Override
    public int hashCode() {
        return 31 * Objects.hash(batchId, paymentRefs, cutOff) + Arrays.hashCode(signature);
    }

    @Override
    public String toString() {
        return "SignedSettlementBatch[" + batchId + ", payments=" + paymentRefs.size() + ", cutOff=" + cutOff
                + ", sig=" + HexFormat.of().formatHex(signature, 0, Math.min(4, signature.length)) + "...]";
    }
}
