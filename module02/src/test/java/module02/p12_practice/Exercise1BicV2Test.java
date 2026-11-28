package module02.p12_practice;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class Exercise1BicV2Test {

    @Test
    void exercise1_eightAndElevenCharacterFormsAreEqual() {
        var shortForm = new Exercise1BicV2("deutdeff");
        var longForm = new Exercise1BicV2(" DEUT DE FF XXX ");
        assertEquals(shortForm, longForm);
        assertEquals(shortForm.hashCode(), longForm.hashCode());
        Set<Exercise1BicV2> sanctioned = new HashSet<>(List.of(longForm));
        assertTrue(sanctioned.contains(shortForm), "screening list must match both spellings");
        assertEquals("DEUTDEFF", shortForm.toString());
        assertEquals("DE", shortForm.countryCode());
        assertNotEquals(shortForm, new Exercise1BicV2("DEUTDEFF500"), "a real branch is a different BIC");
        assertFalse(new Exercise1BicV2("DEUTDEFF500").isPrimaryOffice());
    }

    @Test
    void exercise1_invalidBicsRejectedWithoutEchoingInput() {
        for (String bad : List.of("DEUT", "DEUTDEF", "DEUTDEFF5", "1EUTDEFF", "DEUTD3FF")) {
            var ex = assertThrows(IllegalArgumentException.class, () -> new Exercise1BicV2(bad));
            assertFalse(ex.getMessage().contains(bad));
        }
    }
}
