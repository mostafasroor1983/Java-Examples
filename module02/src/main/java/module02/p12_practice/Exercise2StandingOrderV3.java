package module02.p12_practice;

import module02.p03_valueobjects.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code stream.toList()} (Java 16): an unmodifiable list ({@code Collectors.toList()} gives a mutable (قابل للتغيير بعد الإنشاء) one).</li>
 *   <li>{@code orElse(v)} always evaluates {@code v}; use {@code orElseGet(supplier)} for expensive defaults.</li>
 * </ul>
 */

public record Exercise2StandingOrderV3(String id, String creditorIban,
                                       Money amount, List<LocalDate> schedule) {

    public Exercise2StandingOrderV3 {
        Objects.requireNonNull(id, "payment Id is required");
        Objects.requireNonNull(amount, "amount is required");
        Objects.requireNonNull(creditorIban, "creditorIban is required");
        schedule = List.copyOf(schedule);

        if (amount.amount().compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Money amount should be positive.");

        if (schedule.isEmpty())
            throw new IllegalArgumentException("scheduled dates for recurring payment is empty");

        for (int i = 1; i < schedule.size(); i++) {
            if (!schedule.get(i).isAfter(schedule.get(i - 1))) {
                throw new IllegalArgumentException("schedule must be strictly increasing");
            }
        }
    }


    public static Exercise2StandingOrderV3 of(String id, String creditorIban, Money amount, List<LocalDate> dates) {
        List<LocalDate> list = new ArrayList<>(new TreeSet<>(dates));
        return new Exercise2StandingOrderV3(id, creditorIban, amount, list);
    }


    public Exercise2StandingOrderV3 withAmount(Money newAmount) {
        if (!amount.currency().getCurrencyCode().equals(newAmount.currency().getCurrencyCode()))
            throw new IllegalArgumentException("Amount should of the same currecny");
        return new Exercise2StandingOrderV3(id, creditorIban, newAmount, schedule);
    }

    public List<LocalDate> skipNext(LocalDate today) {
        var localDates = nextExecutionOnOrAfter(today)
                .map(excepted -> schedule.stream().filter(d -> !excepted.equals(d)).toList())
                .orElse(List.of());
        return List.copyOf(localDates);
    }

    public Optional<LocalDate> nextExecutionOnOrAfter(LocalDate today) {
        return schedule.stream()
                .filter(date -> date.isAfter(today))
                .findFirst();
    }


}