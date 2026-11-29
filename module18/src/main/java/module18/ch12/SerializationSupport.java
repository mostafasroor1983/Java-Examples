package module18.ch12;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.UncheckedIOException;

/**
 * Small helpers used by the chapter 12 examples and tests.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>try-with-resources: closes resources in reverse order; a failure in {@code close()} is added as a suppressed exception (استثناء مكبوت مرفق بالاستثناء الأساسي).</li>
 *   <li>{@code ObjectInputFilter} (Java 9): allow-list for deserialization (إلغاء التسلسل: إعادة بناء الكائن من البايتات); reject everything else.</li>
 *   <li>{@code readObject}: acts like a public constructor; copy and validate everything.</li>
 * </ul>
 */
public final class SerializationSupport {
    private SerializationSupport() {
    }

    public static byte[] serialize(Object o) {
        try (var bytes = new ByteArrayOutputStream(); var out = new ObjectOutputStream(bytes)) {
            out.writeObject(o);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Deserializes with an optional filter (null = no filter: DANGEROUS for untrusted input). */
    public static Object deserialize(byte[] data, ObjectInputFilter filter) throws IOException, ClassNotFoundException {
        try (var in = new ObjectInputStream(new ByteArrayInputStream(data))) {
            if (filter != null) in.setObjectInputFilter(filter);
            return in.readObject();
        }
    }
}
