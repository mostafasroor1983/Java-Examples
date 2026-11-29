package module02.p12_practice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code orElse(v)} always evaluates {@code v}; use {@code orElseGet(supplier)} for expensive defaults.</li>
 *   <li>{@code truncatedTo(unit)}: drop smaller time units (e.g. to the start of the hour).</li>
 * </ul>
 */

public final class Exercise2StandingOrderV2 {

    private final Payment payment;

    // should be ordered per hours
    private final Set<Instant> executionDates;

    public Exercise2StandingOrderV2(Payment payment, Set<Instant> executionDates) {
        this.executionDates = new TreeSet<>(executionDates);
        this.payment = payment;
    }

    public Optional<Instant> nextExecutionOnOrAfter(Instant today) {
        Instant instant = today.truncatedTo(TimeUnit.HOURS.toChronoUnit());
        return executionDates.stream()
                .filter(instant1 -> instant1.truncatedTo(TimeUnit.HOURS.toChronoUnit()).equals(instant))
                .skip(1)
                .findFirst();
    }


    public Set<Instant> skipNext(Instant today) {
        return Set.copyOf(
                nextExecutionOnOrAfter(today)
                        .map(t1 -> executionDates.stream()
                                .filter(instant1 -> !instant1.truncatedTo(TimeUnit.HOURS.toChronoUnit()).equals(t1))
                                .collect(Collectors.toSet()))
                        .orElse(Set.of())
        );
    }


    public static Exercise2StandingOrderV2 of(Payment payment, Set<Instant> instants) {
        return new Exercise2StandingOrderV2(payment, instants);
    }
}


record Payment(String idempotentKey, BigDecimal amount) {

    public Payment {
        Objects.requireNonNull(idempotentKey, "idempotentKey");
        Objects.requireNonNull(amount, "Amount");
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Amount must be positive.");
        }
    }

    Payment withAmount(BigDecimal newAmount) {
        return new Payment(idempotentKey, newAmount);
    }
}