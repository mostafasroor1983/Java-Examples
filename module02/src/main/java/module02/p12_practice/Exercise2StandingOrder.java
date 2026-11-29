package module02.p12_practice;

import module02.p03_valueobjects.Money;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Exercise 2 (deep immutability (غير قابل للتغيير بعد الإنشاء)) - a standing order (أمر دفع دوري ثابت ينفذه البنك تلقائياً) (recurring payment). Reference solution.
 *
 * <p>Requirements: the execution schedule is a strictly increasing, duplicate-free list of dates; the record must be
 * deeply immutable (callers cannot change the schedule through the constructor argument or the accessor); every
 * "change" returns a new instance: {@code withAmount}, {@code skipNext} (the customer skips one payment) and
 * {@code nextExecutionOnOrAfter}.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable copies; reject {@code null}s.</li>
 * </ul>
 */
public record Exercise2StandingOrder(String id, String creditorIban, Money amount, List<LocalDate> schedule) {
    public Exercise2StandingOrder {
        Objects.requireNonNull(id);
        Objects.requireNonNull(creditorIban);
        Objects.requireNonNull(amount);
        if (!amount.isPositive()) throw new IllegalArgumentException("amount must be positive");
        schedule = List.copyOf(schedule); // copy first (rejects nulls), then validate the copy
        for (int i = 1; i < schedule.size(); i++) {
            if (!schedule.get(i).isAfter(schedule.get(i - 1))) {
                throw new IllegalArgumentException("schedule must be strictly increasing");
            }
        }
    }

    /** Convenience factory that sorts and de-duplicates. */
    public static Exercise2StandingOrder of(String id, String iban, Money amount, List<LocalDate> dates) {
        return new Exercise2StandingOrder(id, iban, amount, new ArrayList<>(new TreeSet<>(dates)));
    }

    public Exercise2StandingOrder withAmount(Money newAmount) {
        return new Exercise2StandingOrder(id, creditorIban, newAmount, schedule);
    }

    public Exercise2StandingOrder skipNext(LocalDate today) {
        List<LocalDate> next = new ArrayList<>(schedule);
        next.stream().filter(d -> !d.isBefore(today)).findFirst().ifPresent(next::remove);
        return new Exercise2StandingOrder(id, creditorIban, amount, next);
    }

    public java.util.Optional<LocalDate> nextExecutionOnOrAfter(LocalDate today) {
        return schedule.stream().filter(d -> !d.isBefore(today)).findFirst();
    }
}
