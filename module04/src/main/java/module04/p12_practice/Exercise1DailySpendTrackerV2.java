package module04.p12_practice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class Exercise1DailySpendTrackerV2 {

    record CardDay(String cardToken, LocalDate day) {
    }

    record Card(String cardToken, BigDecimal balance, LocalDate expiresAt) {
    }

    enum Side {CREDIT, DEBIT}

    record Entry(String ref, BigDecimal amount, Card card, Side side, LocalDate day) {
        Entry withSide(Side newSide) {
            return new Entry(ref, amount, card, newSide, day);
        }
    }

    Map<CardDay, List<Entry>> authorizationsMap = new ConcurrentHashMap<>();

    public void tryAuthorize(Entry entry) {
        CardDay cardDay = new CardDay(entry.card().cardToken, entry.day);
        List<Entry> entries1 = new LinkedList<>();

        authorizationsMap.compute(cardDay, (cardDay1, entries) -> {
            if (entries != null) {
                BigDecimal totalAuthorizedBalance = entries.stream().map(Entry::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

                if (totalAuthorizedBalance.compareTo(new BigDecimal("1000")) > 0)
                    throw new IllegalArgumentException("You passed the authorization limit balance.");

                entries1.addAll(entries);
                entries1.add(entry);
                return entries1;
            } else {
                entries1.add(entry);
                return entries1;
            }
        });
    }

    public void release(Entry entry) {
        CardDay cardDay = new CardDay(entry.card().cardToken, entry.day);
        entry = entry.side.equals(Side.CREDIT) ? entry.withSide(Side.DEBIT) : entry.withSide(Side.CREDIT);
        authorizationsMap.computeIfAbsent(cardDay, (k) -> new ArrayList<>()).add(entry);
    }

    public void purgeBefore(LocalDate today) {
        authorizationsMap = authorizationsMap.entrySet().stream().filter(entry -> !entry.getKey().day().isAfter(today)).collect(Collectors.toConcurrentMap(entry -> entry.getKey(), entry -> entry.getValue()));
    }
}
