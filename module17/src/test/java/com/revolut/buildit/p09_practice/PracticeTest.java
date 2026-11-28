package com.revolut.buildit.p09_practice;

import com.revolut.buildit.p09_practice.Exercise1WeightedRoundRobin.Backend;
import com.revolut.buildit.p09_practice.Exercise2QuoteBook.Outcome;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;

import static org.assertj.core.api.Assertions.*;

/** Acceptance tests for the module17 practice exercises. */
class PracticeTest {

    @Test
    void exercise1_smoothInterleavingAndExactRatios() {
        var wrr = new Exercise1WeightedRoundRobin(List.of(new Backend("A", 5), new Backend("B", 1), new Backend("C", 1)));
        assertThat(wrr.nextN(7)).as("nginx smooth WRR sequence").containsExactly("A", "A", "B", "A", "C", "A", "A");
        var wrr2 = new Exercise1WeightedRoundRobin(List.of(new Backend("A", 5), new Backend("B", 3), new Backend("C", 2), new Backend("OFF", 0)));
        var picks = wrr2.nextN(1_000);
        assertThat(picks.stream().filter("A"::equals).count()).isEqualTo(500);
        assertThat(picks.stream().filter("B"::equals).count()).isEqualTo(300);
        assertThat(picks).doesNotContain("OFF");
        for (int i = 2; i < picks.size(); i++) {
            assertThat(picks.get(i).equals("A") && picks.get(i - 1).equals("A") && picks.get(i - 2).equals("A"))
                    .as("no run of 3 A's at index " + i).isFalse();
        }
    }

    @Test
    void exercise1_exactUnderConcurrencyAndValidation() throws Exception {
        var wrr = new Exercise1WeightedRoundRobin(List.of(new Backend("A", 2), new Backend("B", 1)));
        Map<String, LongAdder> counts = new ConcurrentHashMap<>();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        for (int t = 0; t < 8; t++) pool.submit(() -> { start.await(); for (int i = 0; i < 3_000; i++) counts.computeIfAbsent(wrr.next(), k -> new LongAdder()).increment(); return null; });
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        assertThat(counts.get("A").sum()).isEqualTo(16_000);
        assertThat(counts.get("B").sum()).isEqualTo(8_000);
        assertThatThrownBy(() -> new Exercise1WeightedRoundRobin(List.of(new Backend("A", 0)))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Exercise1WeightedRoundRobin(List.of(new Backend("A", 1), new Backend("A", 2)))).isInstanceOf(IllegalArgumentException.class);
    }

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2024-03-01T10:00:00Z"));

    @Test
    void exercise2_executeByIdOnceBeforeExpiry() {
        var book = new Exercise2QuoteBook(now::get, Duration.ofSeconds(30));
        var q = book.issue("GBP", "EUR", new BigDecimal("100.00"), new BigDecimal("1.16789"));
        assertThat(q.buyAmount()).isEqualByComparingTo("116.78");
        assertThat(book.execute(q.id()).outcome()).isEqualTo(Outcome.EXECUTED);
        assertThat(book.execute(q.id()).outcome()).isEqualTo(Outcome.ALREADY_USED);
        assertThat(book.execute("forged-id").outcome()).isEqualTo(Outcome.UNKNOWN_QUOTE);

        var late = book.issue("GBP", "EUR", BigDecimal.TEN, BigDecimal.ONE);
        now.set(now.get().plusSeconds(30));
        assertThat(book.execute(late.id()).outcome()).as("expires exactly at validity").isEqualTo(Outcome.EXPIRED);
        book.issue("GBP", "EUR", BigDecimal.TEN, BigDecimal.ONE);
        now.set(now.get().plusSeconds(31));
        assertThat(book.purgeExpired()).isEqualTo(1);
        assertThat(book.openQuotes()).isZero();
    }

    @Test
    void exercise2_doubleTapExecutesOnce() throws Exception {
        var book = new Exercise2QuoteBook(now::get, Duration.ofMinutes(1));
        var q = book.issue("USD", "JPY", new BigDecimal("50.00"), new BigDecimal("150.5"));
        AtomicInteger executed = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 64; i++) pool.submit(() -> { start.await(); if (book.execute(q.id()).outcome() == Outcome.EXECUTED) executed.incrementAndGet(); return null; });
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        assertThat(executed.get()).isEqualTo(1);
        assertThatThrownBy(() -> book.issue("USD", "JPY", BigDecimal.ZERO, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
    }
}
