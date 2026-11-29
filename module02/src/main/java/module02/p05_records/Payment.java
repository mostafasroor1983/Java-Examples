package module02.p05_records;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Records give you equals/hashCode/toString for free, but they are only shallowly immutable (غير قابل للتغيير بعد الإنشاء):
 * copy mutable (قابل للتغيير بعد الإنشاء) components in the compact constructor.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 * </ul>
 */
public record Payment(String id, BigDecimal amount, String currency, List<String> tags) {
    public Payment {
        Objects.requireNonNull(id, "id");

        // It is better to normalise scale for amount
        Objects.requireNonNull(amount, "amount");
        //amount = amount.setScale(2, RoundingMode.HALF_EVEN);

        Objects.requireNonNull(currency, "currency");
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        tags = List.copyOf(tags); // defensive copy (نسخة دفاعية تمنع التعديل من الخارج), also rejects nulls
    }

    /**
     * Static factory (دالة إنشاء ثابتة بدل المنشئ) for the common case.
     */
    public static Payment of(String id, String amount, String currency) {
        return new Payment(id, new BigDecimal(amount), currency, List.of());
    }


    //return a new instance with the new tag to maintain immutability.
    public Payment withTag(String tag) {
        var copy = new ArrayList<>(tags);
        copy.add(tag);
        return new Payment(id, amount, currency, copy);
    }
}
