package module07.p09_practice;

import module07.p09_practice.Exercise1CardEventParser.*;
import module07.p09_practice.Exercise2KycDecision.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module07 practice exercises. */
class PracticeTest {

    private static final String FILE = """
            # scheme file 2024-03-01
            AUTH,T1,25.00,EUR
            CLEAR,T1,25.00

            CLEAR,T2,-10.00
            CHARGEBACK,T3,4837
            AUTH,T4,abc,EUR
            REFUND,T5,1.00
            AUTH,T6,,EUR
            """;

    @Test
    void exercise1_parsesValidLinesAndCollectsErrors() {
        ParseResult r = Exercise1CardEventParser.parse(FILE);
        assertEquals(List.of(new Authorisation("T1", new BigDecimal("25.00"), "EUR"), new Clearing("T1", new BigDecimal("25.00")),
                new Clearing("T2", new BigDecimal("-10.00")), new Chargeback("T3", "4837")), r.events());
        assertEquals(List.of("line 7: invalid amount", "line 8: unknown record type", "line 9: empty field"), r.errors());
    }

    @Test
    void exercise1_describeWithRecordPatterns() {
        assertEquals("auth T1 25.00 EUR", Exercise1CardEventParser.describe(new Authorisation("T1", new BigDecimal("25.00"), "EUR")));
        assertEquals("refund clearing T2", Exercise1CardEventParser.describe(new Clearing("T2", new BigDecimal("-1"))));
        assertEquals("clearing T1 100", Exercise1CardEventParser.describe(new Clearing("T1", new BigDecimal("1E+2"))));
        assertEquals("chargeback T3 reason 4837", Exercise1CardEventParser.describe(new Chargeback("T3", "4837")));
    }

    private static final LocalDate TODAY = LocalDate.of(2024, 3, 1);

    @Test
    void exercise2_individualRules() {
        assertEquals(Decision.APPROVE, Exercise2KycDecision.decide(new Individual("A", LocalDate.of(1990, 1, 1), "DE", false), TODAY));
        assertEquals(Decision.REVIEW, Exercise2KycDecision.decide(new Individual("B", LocalDate.of(1970, 1, 1), "FR", true), TODAY));
        assertEquals(Decision.REJECT, Exercise2KycDecision.decide(new Individual("C", LocalDate.of(2006, 3, 2), "DE", false), TODAY),
                "turns 18 tomorrow");
        assertEquals(Decision.APPROVE, Exercise2KycDecision.decide(new Individual("D", LocalDate.of(2006, 3, 1), "DE", false), TODAY),
                "18th birthday today");
        assertEquals(Decision.REJECT, Exercise2KycDecision.decide(new Individual("E", LocalDate.of(1990, 1, 1), "KP", true), TODAY),
                "sanctions beat PEP review");
    }

    @Test
    void exercise2_businessRules() {
        assertEquals(Decision.REVIEW, Exercise2KycDecision.decide(new Business("X", LocalDate.of(2010, 1, 1), "DE", "RETAIL", 0), TODAY));
        assertEquals(Decision.REVIEW, Exercise2KycDecision.decide(new Business("Y", LocalDate.of(2023, 6, 1), "DE", "CRYPTO", 2), TODAY));
        assertEquals(Decision.APPROVE, Exercise2KycDecision.decide(new Business("Z", LocalDate.of(2020, 6, 1), "DE", "CRYPTO", 2), TODAY));
        assertEquals(Decision.REJECT, Exercise2KycDecision.decide(new Business("W", LocalDate.of(2020, 6, 1), "IR", "RETAIL", 1), TODAY));
    }
}
