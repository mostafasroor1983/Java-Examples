package module01.p09_hexagonal;

import module01.p02_immutability.Money;

import java.util.Objects;

/**
 * Inbound command. The idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) is supplied by the client so retries (إعادة المحاولة) over the network are safe.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 * </ul>
 */
public record TransferCommand(String idempotencyKey, String fromAccount, String toAccount, Money amount) {
    public TransferCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(fromAccount, "fromAccount");
        Objects.requireNonNull(toAccount, "toAccount");
        Objects.requireNonNull(amount, "amount");
        if (idempotencyKey.isBlank()) throw new IllegalArgumentException("idempotency key required");
        if (fromAccount.equals(toAccount)) throw new IllegalArgumentException("from and to must differ");
        if (amount.isNegative() || amount.amount().signum() == 0) throw new IllegalArgumentException("amount must be positive");
    }
}
