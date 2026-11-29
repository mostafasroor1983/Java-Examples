package module08.p09_practice;

import module08.p09_practice.Exercise1ErrorClassifier.ApiError;
import module08.p09_practice.Exercise1ErrorClassifier.BusinessRuleException;
import module08.p09_practice.Exercise2CompensatingTransfer.AccountSystem;
import module08.p09_practice.Exercise2CompensatingTransfer.ManualInterventionRequired;
import module08.p09_practice.Exercise2CompensatingTransfer.Result;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module08 practice exercises. */
class PracticeTest {

    @Test
    void exercise1_walksCauseChainToMostSpecificKnownCause() {
        Throwable wrapped = new CompletionException(new ExecutionException(new SocketTimeoutException("read timed out")));
        assertEquals(new ApiError(504, "UPSTREAM_TIMEOUT", true, "The payment is being processed."), Exercise1ErrorClassifier.classify(wrapped));
        assertEquals(422, Exercise1ErrorClassifier.classify(
                new RuntimeException(new BusinessRuleException("LIMIT_EXCEEDED", "Daily limit exceeded."))).status());
        assertEquals("LIMIT_EXCEEDED", Exercise1ErrorClassifier.classify(new BusinessRuleException("LIMIT_EXCEEDED", "x")).code());
        assertEquals(503, Exercise1ErrorClassifier.classify(new IOException("connection refused")).status());
        assertEquals(400, Exercise1ErrorClassifier.classify(new IllegalArgumentException("amount=-5")).status());
    }

    @Test
    void exercise1_unknownErrorsNeverLeakInternals() {
        ApiError e = Exercise1ErrorClassifier.classify(new IllegalStateException("password=hunter2 host=db-prod-3"));
        assertEquals(500, e.status());
        assertFalse(e.message().contains("hunter2") || e.message().contains("db-prod"));
        assertFalse(Exercise1ErrorClassifier.classify(new IllegalArgumentException("PAN 4111111111111111")).message().contains("4111"));
        RuntimeException a = new RuntimeException("a"), b = new RuntimeException("b", a);
        a.initCause(b); // cycle
        assertEquals(500, Exercise1ErrorClassifier.classify(a).status(), "no infinite loop");
    }

    /** In-memory account system with failure injection. */
    static final class Bank implements AccountSystem {
        final Map<String, BigDecimal> balances = new HashMap<>();
        boolean failCredits;

        Bank with(String acc, String bal) {
            balances.put(acc, new BigDecimal(bal));
            return this;
        }

        public void debit(String account, BigDecimal amount) {
            BigDecimal b = balances.get(account);
            if (b == null || b.compareTo(amount) < 0) throw new IllegalStateException("insufficient funds");
            balances.put(account, b.subtract(amount));
        }

        public void credit(String account, BigDecimal amount) {
            if (failCredits || !balances.containsKey(account)) throw new IllegalStateException("credit rejected: " + account);
            balances.merge(account, amount, BigDecimal::add);
        }
    }

    @Test
    void exercise2_completedAndCompensated() {
        Bank src = new Bank().with("A", "100"), dst = new Bank().with("B", "0");
        assertEquals(Result.COMPLETED, Exercise2CompensatingTransfer.transfer("t1", src, "A", dst, "B", BigDecimal.TEN));
        assertEquals(new BigDecimal("90"), src.balances.get("A"));
        assertEquals(Result.COMPENSATED, Exercise2CompensatingTransfer.transfer("t2", src, "A", dst, "CLOSED", BigDecimal.TEN));
        assertEquals(new BigDecimal("90"), src.balances.get("A"), "money returned to the source");
        assertThrows(IllegalStateException.class, () -> Exercise2CompensatingTransfer.transfer("t3", src, "A", dst, "B", new BigDecimal("1000")),
                "debit failure propagates, nothing to undo");
    }

    @Test
    void exercise2_doubleFailureEscalatesWithBothCauses() {
        Bank src = new Bank().with("A", "100"), dst = new Bank().with("B", "0");
        dst.failCredits = true;
        src.failCredits = true; // compensation (إجراء تعويضي يعكس أثر خطوة سابقة) fails too
        var ex = assertThrows(ManualInterventionRequired.class,
                () -> Exercise2CompensatingTransfer.transfer("t9", src, "A", dst, "B", BigDecimal.TEN));
        assertEquals("t9", ex.transferId());
        assertTrue(ex.getCause().getMessage().contains("B"), "cause = credit failure");
        assertEquals(1, ex.getSuppressed().length, "suppressed = compensation failure");
        assertTrue(ex.getSuppressed()[0].getMessage().contains("A"));
    }
}
