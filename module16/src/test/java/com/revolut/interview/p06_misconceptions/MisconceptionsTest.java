package com.revolut.interview.p06_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    private static BigDecimal amt(String s) {
        return new BigDecimal(s);
    }

    @Test
    void m01_bad_divideWithoutScaleThrows() {
        var e = assertThrows(ArithmeticException.class, () -> M01BigDecimalDivide.badShare(amt("100.00"), 3));
        assertTrue(e.getMessage().contains("Non-terminating"));
    }

    @Test
    void m01_good_sharesAddUpToTheTotal() {
        BigDecimal[] shares = M01BigDecimalDivide.goodSplit(amt("100.00"), 3);
        assertArrayEquals(new BigDecimal[]{amt("33.34"), amt("33.33"), amt("33.33")}, shares);
        assertEquals(amt("100.00"), Arrays.stream(shares).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Test
    void m02_bad_selfTransferCreatesMoney() {
        Map<String, BigDecimal> b = M02SelfTransfer.accounts("A", "100");
        M02SelfTransfer.badTransfer(b, "A", "A", amt("40"));
        assertEquals(amt("140"), b.get("A"));
    }

    @Test
    void m02_good_selfTransferRejected() {
        Map<String, BigDecimal> b = M02SelfTransfer.accounts("A", "100");
        assertThrows(IllegalArgumentException.class, () -> M02SelfTransfer.goodTransfer(b, "A", "A", amt("40")));
        assertEquals(amt("100"), b.get("A"));
    }

    @Test
    void m03_bad_negativeWithdrawalIncreasesBalance() {
        var a = new M03NegativeAmounts.BadAccount(amt("100"));
        a.withdraw(amt("-50"));
        assertEquals(amt("150"), a.balance());
    }

    @Test
    void m03_good_negativeAmountCannotBeCreated() {
        assertThrows(IllegalArgumentException.class, () -> new M03NegativeAmounts.PositiveAmount(amt("-50")));
        var a = new M03NegativeAmounts.GoodAccount(amt("100"));
        a.withdraw(new M03NegativeAmounts.PositiveAmount(amt("30")));
        assertEquals(amt("70"), a.balance());
    }

    @Test
    void m04_bad_reopeningWipesTheBalance() {
        var bank = new M04SilentOverwrite.BadBank();
        bank.open("A");
        bank.accounts.put("A", amt("500"));
        bank.open("A");
        assertEquals(BigDecimal.ZERO, bank.accounts.get("A"));
    }

    @Test
    void m04_good_duplicateOpenRejected() {
        var bank = new M04SilentOverwrite.GoodBank();
        bank.open("A");
        bank.accounts.put("A", amt("500"));
        assertThrows(IllegalStateException.class, () -> bank.open("A"));
        assertEquals(amt("500"), bank.accounts.get("A"));
    }

    @Test
    void m05_bad_unknownTargetFailsAfterTheDebit() {
        Map<String, BigDecimal> b = new HashMap<>(Map.of("A", amt("100")));
        assertThrows(NullPointerException.class, () -> M05NullForNotFound.badTransfer(b, "A", "ghost", amt("40")));
        assertEquals(amt("60"), b.get("A"), "40 vanished");
    }

    @Test
    void m05_good_validateEverythingFirst() {
        Map<String, BigDecimal> b = new HashMap<>(Map.of("A", amt("100")));
        assertThrows(IllegalArgumentException.class, () -> M05NullForNotFound.goodTransfer(b, "A", "ghost", amt("40")));
        assertEquals(amt("100"), b.get("A"));
    }
}
