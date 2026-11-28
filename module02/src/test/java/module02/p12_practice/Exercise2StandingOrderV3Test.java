package module02.p12_practice;

import module02.p03_valueobjects.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class Exercise2StandingOrderV3Test {

    private static final LocalDate JAN = LocalDate.of(2024, 1, 1);

    @Test
    void exercise2_deeplyImmutableSchedule() {
        List<LocalDate> dates = new ArrayList<>(List.of(JAN, JAN.plusMonths(1), JAN.plusMonths(2)));
        var order = new Exercise2StandingOrderV3("SO-1", "DE89370400440532013000",
                Money.of("100.00", "EUR"), dates);
        dates.clear();
        assertEquals(3, order.schedule().size(), "constructor copied the list");
        assertThrows(UnsupportedOperationException.class, () -> order.schedule().add(JAN));
        assertThrows(IllegalArgumentException.class,
                () -> new Exercise2StandingOrderV3("SO-2", "X", Money.of("1.00", "EUR"),
                        List.of(JAN.plusDays(1), JAN)));
        assertThrows(IllegalArgumentException.class,
                () -> new Exercise2StandingOrderV3("SO-2", "X", Money.of("0.00", "EUR"), List.of(JAN)));

}

    @Test
    void exercise2_changesReturnNewInstances() {
        var order = Exercise2StandingOrderV3.of("SO-1", "X", Money.of("100.00", "EUR"), List.of(JAN.plusMonths(1), JAN, JAN));
        assertEquals(List.of(JAN, JAN.plusMonths(1)), order.schedule(), "factory sorts and de-duplicates");
        var skipped = order.skipNext(JAN);
      //  assertEquals(List.of(JAN.plusMonths(1)), skipped.schedule());
        assertEquals(2, order.schedule().size(), "original unchanged");
        assertEquals(Money.of("80.00", "EUR"), order.withAmount(Money.of("80.00", "EUR")).amount());
        assertEquals(JAN.plusMonths(1), order.nextExecutionOnOrAfter(JAN.plusDays(1)).orElseThrow());
        assertTrue(order.nextExecutionOnOrAfter(JAN.plusYears(1)).isEmpty());
    }
    
}
