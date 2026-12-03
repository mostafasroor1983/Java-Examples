package module07.p10_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_recordAcceptsGarbage() {
        var m = new M01RecordsValidate.BadMoney(new BigDecimal("-5"), "eur");
        assertEquals("eur", m.currency());
        assertDoesNotThrow(() -> new M01RecordsValidate.BadMoney(null, null));
    }

    @Test
    void m01_good_compactConstructorValidatesAndNormalises() {
        assertThrows(IllegalArgumentException.class, () -> new M01RecordsValidate.GoodMoney(new BigDecimal("-5"), "EUR"));
        assertThrows(IllegalArgumentException.class, () -> new M01RecordsValidate.GoodMoney(BigDecimal.ONE, "eur"));
        assertThrows(NullPointerException.class, () -> new M01RecordsValidate.GoodMoney(null, "EUR"));
        assertEquals(new BigDecimal("1.00"), new M01RecordsValidate.GoodMoney(BigDecimal.ONE, "EUR").amount());
    }

    @Test
    void m02_bad_newCaseFallsIntoDefault() {
        assertEquals("IGNORED", M02DefaultHidesNewCases.badLedgerAction(new M02DefaultHidesNewCases.Refunded("r-1")));
    }

    @Test
    void m02_good_exhaustiveSwitchHandlesEveryCase() {
        assertEquals("REVERSE r-1", M02DefaultHidesNewCases.goodLedgerAction(new M02DefaultHidesNewCases.Refunded("r-1")));
        assertEquals("HOLD a-1", M02DefaultHidesNewCases.goodLedgerAction(new M02DefaultHidesNewCases.Authorized("a-1")));
    }

    @Test
    void m03_bad_nullSelectorThrows() {
        assertThrows(NullPointerException.class, () -> M03SwitchOnNull.badDescribe(null));
    }

    @Test
    void m03_good_caseNull() {
        assertEquals("missing", M03SwitchOnNull.goodDescribe(null));
        assertEquals("number:7", M03SwitchOnNull.goodDescribe(7));
    }

    @Test
    void m04_bad_varDiamondAcceptsAnyType() {
        List<?> amounts = M04VarInfersObject.badCollect();
        assertInstanceOf(String.class, amounts.get(1));
    }

    @Test
    void m04_good_explicitTypeArgument() {
        assertEquals(List.of(new BigDecimal("10.00")), M04VarInfersObject.goodCollect());
    }

    @Test
    void m05_bad_textBlockEndsWithNewline() {
        assertTrue(M05TextBlockNewline.badPayload().endsWith("\n"));
        assertNotEquals("{\"id\":\"p-1\",\"amount\":\"10.00\"}", M05TextBlockNewline.badPayload());
    }

    @Test
    void m05_good_exactPayload() {
        assertEquals("{\"id\":\"p-1\",\"amount\":\"10.00\"}", M05TextBlockNewline.goodPayload());
    }

    @Test
    void m06_bad_premiumChargedBothFees() {
        assertEquals(new BigDecimal("2.50"), M06SwitchFallThrough.badFee(M06SwitchFallThrough.Tier.PREMIUM));
    }

    @Test
    void m06_good_arrowSwitchDoesNotFallThrough() {
        assertEquals(new BigDecimal("0.50"), M06SwitchFallThrough.goodFee(M06SwitchFallThrough.Tier.PREMIUM));
    }
}
