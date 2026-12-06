package module04.p12_practice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public class Exercise1DailySpendTrackerV3 {
    private BigDecimal balance;

    record CardDay(String cardToken, LocalDate day) {
    }

    Map<CardDay, BigDecimal> spent = new ConcurrentHashMap<>();

    public Exercise1DailySpendTrackerV3(BigDecimal balance) {
        this.balance = balance;
    }

    public boolean tryAuthorise(String cardToken, LocalDate day, BigDecimal amount) {
        Objects.requireNonNull(amount);
        if (amount.signum() < 0) throw new IllegalArgumentException("Amount should be positive.");

        CardDay cardDay = new CardDay(cardToken, day);
        boolean[] approved = {true};

        spent.compute(cardDay, (cd, current) -> {
            BigDecimal next = current == null ? amount : current.add(amount);
            if (next.compareTo(balance) > 0){
                approved[0] = false;
                return next.subtract(amount);
            }
            return next;
        });

        return approved[0];
    }

    public void release(String cardToken, LocalDate day, BigDecimal amount) {
        spent.computeIfPresent(new CardDay(cardToken, day), (k, current) -> {
            BigDecimal next = current.subtract(amount);
            if (next.signum() < 0) throw new IllegalStateException("release exceeds recorded spend");
            return next.signum() == 0 ? null : next; // returning null removes the entry
        });
    }

    public BigDecimal spentOn(String cardToken, LocalDate day) {
        return spent.getOrDefault(new CardDay(cardToken, day), BigDecimal.ZERO);
    }

    public int purgeBefore(LocalDate today) {
        int before = spent.size();
        spent.keySet().removeIf(k -> k.day().isBefore(today));
        return before - spent.size();
    }

}
