package module02.p12_practice;

import module02.p03_valueobjects.Money;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module02 practice exercises. */
class PracticeTest {

    @Test
    void exercise1_eightAndElevenCharacterFormsAreEqual() {
        var shortForm = new Exercise1Bic("deutdeff");
        var longForm = new Exercise1Bic(" DEUT DE FF XXX ");
        assertEquals(shortForm, longForm);
        assertEquals(shortForm.hashCode(), longForm.hashCode());
        Set<Exercise1Bic> sanctioned = new HashSet<>(List.of(longForm));
        assertTrue(sanctioned.contains(shortForm), "screening list must match both spellings");
        assertEquals("DEUTDEFF", shortForm.toString());
        assertEquals("DE", shortForm.countryCode());
        assertNotEquals(shortForm, new Exercise1Bic("DEUTDEFF500"), "a real branch is a different BIC");
        assertFalse(new Exercise1Bic("DEUTDEFF500").isPrimaryOffice());
    }

    @Test
    void exercise1_invalidBicsRejectedWithoutEchoingInput() {
        for (String bad : List.of("DEUT", "DEUTDEF", "DEUTDEFF5", "1EUTDEFF", "DEUTD3FF")) {
            var ex = assertThrows(IllegalArgumentException.class, () -> new Exercise1Bic(bad));
            assertFalse(ex.getMessage().contains(bad));
        }
    }

    private static final LocalDate JAN = LocalDate.of(2024, 1, 1);

    @Test
    void exercise2_deeplyImmutableSchedule() {
        List<LocalDate> dates = new ArrayList<>(List.of(JAN, JAN.plusMonths(1), JAN.plusMonths(2)));
        var order = new Exercise2StandingOrder("SO-1", "DE89370400440532013000", Money.of("100.00", "EUR"), dates);
        dates.clear();
        assertEquals(3, order.schedule().size(), "constructor copied the list");
        assertThrows(UnsupportedOperationException.class, () -> order.schedule().add(JAN));
        assertThrows(IllegalArgumentException.class,
                () -> new Exercise2StandingOrder("SO-2", "X", Money.of("1.00", "EUR"), List.of(JAN.plusDays(1), JAN)));
        assertThrows(IllegalArgumentException.class,
                () -> new Exercise2StandingOrder("SO-2", "X", Money.of("0.00", "EUR"), List.of(JAN)));
    }

    @Test
    void exercise2_changesReturnNewInstances() {
        var order = Exercise2StandingOrder.of("SO-1", "X", Money.of("100.00", "EUR"), List.of(JAN.plusMonths(1), JAN, JAN));
        assertEquals(List.of(JAN, JAN.plusMonths(1)), order.schedule(), "factory sorts and de-duplicates");
        var skipped = order.skipNext(JAN);
        assertEquals(List.of(JAN.plusMonths(1)), skipped.schedule());
        assertEquals(2, order.schedule().size(), "original unchanged");
        assertEquals(Money.of("80.00", "EUR"), order.withAmount(Money.of("80.00", "EUR")).amount());
        assertEquals(JAN.plusMonths(1), order.nextExecutionOnOrAfter(JAN.plusDays(1)).orElseThrow());
        assertTrue(order.nextExecutionOnOrAfter(JAN.plusYears(1)).isEmpty());
    }
}
