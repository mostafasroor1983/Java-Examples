package module08.p10_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    private static final M01CatchAndLog.BankGateway DOWN = id -> {
        throw new IllegalStateException("bank unavailable");
    };

    @Test
    void m01_bad_failureReportedAsSettled() {
        var s = new M01CatchAndLog.BadSettlement(DOWN);
        assertEquals(M01CatchAndLog.Status.SETTLED, s.settle("p-1"));
        assertEquals(1, s.log.size());
    }

    @Test
    void m01_good_failureIsVisible() {
        assertEquals(M01CatchAndLog.Status.FAILED, new M01CatchAndLog.GoodSettlement(DOWN).settle("p-1"));
    }

    @Test
    void m02_bad_finallyReturnSwallowsTheException() {
        assertEquals("DONE", M02ReturnInFinally.badDebit(() -> {
            throw new IllegalStateException("insufficient funds");
        }));
    }

    @Test
    void m02_good_exceptionPropagatesAndCleanupRuns() {
        AtomicInteger released = new AtomicInteger();
        assertThrows(IllegalStateException.class, () -> M02ReturnInFinally.goodDebit(() -> {
            throw new IllegalStateException("insufficient funds");
        }, released::incrementAndGet));
        assertEquals(1, released.get());
    }

    @Test
    void m03_bad_causeIsLost() {
        var e = assertThrows(M03WrappingLosesCause.PaymentException.class,
                () -> M03WrappingLosesCause.badCharge("p-1", () -> {
                    throw new IllegalStateException("Connection reset");
                }));
        assertNull(e.getCause());
    }

    @Test
    void m03_good_causeAndContextKept() {
        var e = assertThrows(M03WrappingLosesCause.PaymentException.class,
                () -> M03WrappingLosesCause.goodCharge("p-1", () -> {
                    throw new IllegalStateException("Connection reset");
                }));
        assertInstanceOf(IllegalStateException.class, e.getCause());
        assertTrue(e.getMessage().contains("p-1"));
    }

    @Test
    void m04_bad_closeFailureHidesTheRealError() {
        var e = assertThrows(IllegalStateException.class, () -> M04CloseMasksFailure.badExport("x"));
        assertEquals("close failed", e.getMessage());
    }

    @Test
    void m04_good_originalErrorWithCloseFailureSuppressed() {
        var e = assertThrows(IllegalStateException.class, () -> M04CloseMasksFailure.goodExport("x"));
        assertEquals("write failed: disk full", e.getMessage());
        assertEquals("close failed", e.getSuppressed()[0].getMessage());
    }

    @Test
    void m05_bad_permanentErrorRetried() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(M05RetryEverything.InvalidIbanException.class, () -> M05RetryEverything.badRetry(() -> {
            calls.incrementAndGet();
            throw new M05RetryEverything.InvalidIbanException("bad checksum");
        }));
        assertEquals(3, calls.get());
    }

    @Test
    void m05_good_failFastOnPermanent_retryTransient() {
        AtomicInteger calls = new AtomicInteger();
        assertThrows(M05RetryEverything.InvalidIbanException.class, () -> M05RetryEverything.goodRetry(() -> {
            calls.incrementAndGet();
            throw new M05RetryEverything.InvalidIbanException("bad checksum");
        }));
        assertEquals(1, calls.get());

        AtomicInteger attempts = new AtomicInteger();
        assertEquals("OK", M05RetryEverything.goodRetry(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new M05RetryEverything.TransientException("timeout");
            }
            return "OK";
        }));
    }

    @Test
    void m06_bad_cardNumberReachesTheClient() {
        var err = M06LeakyMessages.badToApiError(new IllegalArgumentException("card 4111111111111111 declined"));
        assertTrue(err.message().contains("4111111111111111"));
    }

    @Test
    void m06_good_clientSeesReference_logSeesRedactedDetail() {
        List<String> log = new ArrayList<>();
        var err = M06LeakyMessages.goodToApiError(new IllegalArgumentException("card 4111111111111111 declined"), log::add);
        assertFalse(err.message().contains("4111"));
        assertTrue(log.get(0).contains("****1111"));
        assertFalse(log.get(0).contains("4111111111111111"));
        String ref = err.message().substring(err.message().lastIndexOf(' ') + 1);
        assertTrue(log.get(0).startsWith(ref));
    }
}
