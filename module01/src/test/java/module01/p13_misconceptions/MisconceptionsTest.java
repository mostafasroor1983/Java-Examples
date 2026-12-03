package module01.p13_misconceptions;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Each BAD test shows the wrong assumption failing; each GOOD test shows the fix holding. */
class MisconceptionsTest {

    private static BigDecimal amt(String s) {
        return new BigDecimal(s);
    }

    @Test
    void m01_bad_setterAllowsNegativeBalance() {
        var a = new M01SettersAreEncapsulation.BadAccount();
        a.setBalance(amt("-500"));
        assertEquals(amt("-500"), a.getBalance());
    }

    @Test
    void m01_good_operationsProtectTheInvariant() {
        var a = new M01SettersAreEncapsulation.GoodAccount();
        a.deposit(amt("100"));
        assertThrows(IllegalStateException.class, () -> a.withdraw(amt("150")));
        assertThrows(IllegalArgumentException.class, () -> a.deposit(amt("-1")));
        assertEquals(amt("100"), a.balance());
    }

    @Test
    void m02_bad_callerClearsTheInternalList() {
        var s = new M02LeakyGetters.BadStatement();
        s.record("tx-1");
        s.getTransactions().clear();
        assertTrue(s.getTransactions().isEmpty());
    }

    @Test
    void m02_good_returnedListCannotChangeTheStatement() {
        var s = new M02LeakyGetters.GoodStatement();
        s.record("tx-1");
        assertThrows(UnsupportedOperationException.class, () -> s.transactions().clear());
        assertEquals(List.of("tx-1"), s.transactions());
    }

    @Test
    void m03_bad_inheritanceDoubleCountsBecauseOfParentSelfUse() {
        var log = new M03InheritanceForReuse.BadCountingLog();
        log.addAll(List.of("a", "b", "c"));
        assertEquals(3, log.size());
        assertEquals(6, log.added());
    }

    @Test
    void m03_good_compositionCountsCorrectly() {
        var log = new M03InheritanceForReuse.GoodCountingLog();
        log.addAll(List.of("a", "b", "c"));
        assertEquals(3, log.added());
        assertEquals(3, log.size());
    }

    @Test
    void m04_bad_subtypeBreaksCodeWrittenForTheParent() {
        var current = new M04LspCompiles.BadAccount(amt("100"));
        var fixed = new M04LspCompiles.BadFixedDeposit(amt("1000"));
        assertThrows(UnsupportedOperationException.class,
                () -> M04LspCompiles.chargeMonthlyFee(List.of(current, fixed), amt("5")));
        assertEquals(amt("95"), current.balance(), "half the sweep already happened");
    }

    @Test
    void m04_good_onlyWithdrawableAccountsCanBeSwept() {
        var current = new M04LspCompiles.CurrentAccount(amt("100"));
        M04LspCompiles.chargeMonthlyFeeSafely(List.of(current), amt("5"));
        assertEquals(amt("95"), current.balance());
        // M04LspCompiles.chargeMonthlyFeeSafely(List.of(new M04LspCompiles.FixedDeposit(...)), ...) does not compile
        assertFalse(M04LspCompiles.Withdrawable.class.isAssignableFrom(M04LspCompiles.FixedDeposit.class));
    }

    @Test
    void m05_bad_overrideRunsBeforeSubclassFieldsAreSet() {
        assertEquals("card via null", new M05OverridableCallInConstructor.BadCardProcessor("VISA").label());
    }

    @Test
    void m05_good_subclassPassesFinishedValueUp() {
        assertEquals("card via VISA", new M05OverridableCallInConstructor.GoodCardProcessor("VISA").label());
    }

    @Test
    void m06_good_injectedClockMakesTheWeekendRuleTestable() {
        Clock saturday = Clock.fixed(Instant.parse("2026-12-05T10:00:00Z"), ZoneOffset.UTC);
        Clock monday = Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC);
        assertFalse(new M06HiddenDependencies.GoodSettlementCalendar(saturday).settlesToday());
        assertTrue(new M06HiddenDependencies.GoodSettlementCalendar(monday).settlesToday());
        // The BAD calendar can only ever answer for the real "today"; there is no way to ask about Saturday.
        assertDoesNotThrow(() -> new M06HiddenDependencies.BadSettlementCalendar().settlesToday());
    }
}
