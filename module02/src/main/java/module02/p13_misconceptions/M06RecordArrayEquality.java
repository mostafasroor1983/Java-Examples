package module02.p13_misconceptions;

import java.util.Arrays;

/**
 * Misconception 6: "Records compare all their data by value."
 *
 * <p><b>Why it fails:</b> the generated {@code equals} compares each component with {@code Objects.equals}.
 * For an array that is reference equality, so two signatures with identical bytes are "different" and a
 * duplicate check fails.
 *
 * <p><b>Fix:</b> avoid array components (use {@code List<Byte>} or a dedicated value type), or override
 * {@code equals}/{@code hashCode}/{@code toString} with {@code Arrays.equals}/{@code Arrays.hashCode} and
 * clone the array in and out.
 *
 * <p><b>Takeaway:</b> records give value semantics only if every component has value semantics.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Arrays.equals(a, b)} / {@code Arrays.hashCode(a)}: compare and hash arrays by content.</li>
 * </ul>
 */
public final class M06RecordArrayEquality {
    private M06RecordArrayEquality() {
    }

    /** BAD: array component compared by reference. */
    public record BadSignature(String keyId, byte[] bytes) {
    }

    /** GOOD: content equality, plus defensive copies (نسخة دفاعية تمنع التعديل من الخارج). */
    public record GoodSignature(String keyId, byte[] bytes) {
        public GoodSignature {
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof GoodSignature s && keyId.equals(s.keyId) && Arrays.equals(bytes, s.bytes);
        }

        @Override
        public int hashCode() {
            return 31 * keyId.hashCode() + Arrays.hashCode(bytes);
        }

        @Override
        public String toString() {
            return "GoodSignature[keyId=" + keyId + ", bytes=" + bytes.length + " bytes]";
        }
    }
}
