package module02.p03_valueobjects;

import java.util.Objects;
import java.util.UUID;

/**
 * Typed ID: prevents passing a wallet id where a customer id is expected.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code UUID.randomUUID()}: random 128-bit id ({@code nameUUIDFromBytes}: deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) from input).</li>
 * </ul>
 */
public record CustomerId(UUID value) {
    public CustomerId {
        Objects.requireNonNull(value, "value");
    }

    public static CustomerId random() {
        return new CustomerId(UUID.randomUUID());
    }

    public static CustomerId parse(String s) {
        return new CustomerId(UUID.fromString(s));
    }
}
