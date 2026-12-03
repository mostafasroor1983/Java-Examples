package module04.p13_comparators;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * The one domain type every comparator lesson in this package sorts.
 *
 * <p>{@code reference} is the only nullable field: it is what {@link C05NullHandling} sorts.
 * {@link Status} constants are declared in lifecycle order on purpose, because an enum's natural order is its
 * declaration order (see {@link C07CustomRankOrdering}).
 */
public record Payment(long id, String merchant, BigDecimal amount, Status status, Instant createdAt, String reference) {

    public enum Status { PENDING, PROCESSING, SETTLED, FAILED }

    public Payment {
        Objects.requireNonNull(merchant, "merchant");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
    }

    /** A PENDING payment created {@code id} seconds after a fixed epoch, with no reference. */
    public static Payment of(long id, String merchant, String amount) {
        return new Payment(id, merchant, new BigDecimal(amount), Status.PENDING,
                Instant.ofEpochSecond(1_700_000_000L + id), null);
    }

    public Payment withStatus(Status newStatus) {
        return new Payment(id, merchant, amount, newStatus, createdAt, reference);
    }

    public Payment withReference(String newReference) {
        return new Payment(id, merchant, amount, status, createdAt, newReference);
    }

    public Payment withCreatedAt(Instant newCreatedAt) {
        return new Payment(id, merchant, amount, status, newCreatedAt, reference);
    }
}
