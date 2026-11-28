package module13.p06_practice;

import module13.p06_practice.Exercise1DeadlineFanOut.Result;
import module13.p06_practice.Exercise2SanctionsQuorum.Decision;
import module13.p06_practice.Exercise2SanctionsQuorum.Verdict;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Acceptance tests for the module13 practice exercises. */
class PracticeTest {

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("cancelled");
        }
    }

    @Test
    void exercise1_okTimedOutAndFailedPerAccount() throws Exception {
        AtomicInteger interrupted = new AtomicInteger();
        var results = Exercise1DeadlineFanOut.load(List.of("ACC-1", "ACC-SLOW", "ACC-BROKEN", "ACC-2"), acc -> switch (acc) {
            case "ACC-SLOW" -> {
                try {
                    Thread.sleep(10_000);
                } catch (InterruptedException e) {
                    interrupted.incrementAndGet();
                    Thread.currentThread().interrupt();
                }
                yield "late";
            }
            case "ACC-BROKEN" -> throw new IllegalStateException("ledger down");
            default -> { sleep(20); yield "balance of " + acc; }
        }, Duration.ofMillis(300));

        assertEquals(List.of("ACC-1", "ACC-SLOW", "ACC-BROKEN", "ACC-2"), List.copyOf(results.keySet()), "input order");
        assertEquals(new Result.Ok<>("balance of ACC-1"), results.get("ACC-1"));
        assertEquals(new Result.TimedOut<>(), results.get("ACC-SLOW"));
        assertEquals(new Result.Failed<>("IllegalStateException"), results.get("ACC-BROKEN"));
        assertEquals(1, interrupted.get(), "straggler was cancelled, not left running");
    }

    @Test
    void exercise1_thousandsOfAccountsWithinOneDeadline() throws Exception {
        List<Integer> accounts = java.util.stream.IntStream.range(0, 5_000).boxed().toList();
        long t0 = System.nanoTime();
        var results = Exercise1DeadlineFanOut.load(accounts, a -> { sleep(50); return a; }, Duration.ofSeconds(10));
        assertTrue(results.values().stream().allMatch(r -> r instanceof Result.Ok<?>));
        assertTrue(Duration.ofNanos(System.nanoTime() - t0).toMillis() < 5_000, "virtual threads: 5000 x 50 ms blocking in parallel");
    }

    private final Instant farDeadline = Instant.now().plusSeconds(10);

    private static Callable<Verdict> after(long ms, Verdict v, Set<String> seenRequestIds) {
        return () -> {
            seenRequestIds.add(Exercise2SanctionsQuorum.REQUEST_ID.get()); // ScopedValue visible in the subtask
            Thread.sleep(ms);
            return v;
        };
    }

    @Test
    void exercise2_quorumApprovesAndRequestIdPropagates() throws Exception {
        Set<String> seen = ConcurrentHashMap.newKeySet();
        var d = Exercise2SanctionsQuorum.screen("REQ-42",
                List.of(after(10, Verdict.CLEAR, seen), after(20, Verdict.CLEAR, seen), after(5_000, Verdict.CLEAR, seen)), 2, farDeadline);
        assertEquals(Decision.APPROVE, d);
        assertEquals(Set.of("REQ-42"), seen);
    }

    @Test
    void exercise2_anyHitBlocksAndMissingAnswersMeanReview() throws Exception {
        Set<String> seen = ConcurrentHashMap.newKeySet();
        assertEquals(Decision.BLOCK, Exercise2SanctionsQuorum.screen("R1",
                List.of(after(10, Verdict.CLEAR, seen), after(15, Verdict.HIT, seen), after(5_000, Verdict.CLEAR, seen)), 2, farDeadline));
        Callable<Verdict> broken = () -> { throw new IllegalStateException("provider down"); };
        assertEquals(Decision.REVIEW, Exercise2SanctionsQuorum.screen("R2",
                List.of(after(10, Verdict.CLEAR, seen), broken, broken), 2, farDeadline), "never auto-approve without quorum");
        assertEquals(Decision.REVIEW, Exercise2SanctionsQuorum.screen("R3",
                List.of(after(10, Verdict.CLEAR, seen), after(5_000, Verdict.CLEAR, seen), after(5_000, Verdict.CLEAR, seen)), 2,
                Instant.now().plusMillis(200)), "deadline reached with one answer");
        assertThrows(IllegalArgumentException.class, () -> Exercise2SanctionsQuorum.screen("R4", List.of(), 1, farDeadline));
    }
}
