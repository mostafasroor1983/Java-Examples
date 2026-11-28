package com.revolut.interview.p05_practice;

import com.revolut.interview.p05_practice.Exercise1OverdraftAccount.Result;
import com.revolut.interview.p05_practice.Exercise2StatementPager.Txn;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.*;

/** Acceptance tests for the module16 practice exercises. */
class PracticeTest {
    private static BigDecimal d(String s) {
        return new BigDecimal(s);
    }

    @Test
    void exercise1_overdraftLimitAndOneOffFee() {
        var acc = new Exercise1OverdraftAccount(d("100"), d("5"));
        acc.deposit(d("50"));
        assertThat(acc.withdraw(d("60"))).isEqualTo(Result.OK);
        assertThat(acc.balance()).isEqualByComparingTo("-15.00"); // -10 then fee 5
        assertThat(acc.statement()).extracting(Exercise1OverdraftAccount.Entry::type)
                .containsExactly("DEPOSIT", "WITHDRAWAL", "OVERDRAFT_FEE");
        assertThat(acc.withdraw(d("80"))).as("already overdrawn: no second fee").isEqualTo(Result.OK);
        assertThat(acc.balance()).isEqualByComparingTo("-95.00");
        assertThat(acc.withdraw(d("5.01"))).isEqualTo(Result.DECLINED);
        assertThat(acc.balance()).isEqualByComparingTo("-95.00");
        assertThat(acc.statement()).hasSize(4);
    }

    @Test
    void exercise1_feeCannotPushBeyondLimit() {
        var acc = new Exercise1OverdraftAccount(d("100"), d("5"));
        assertThat(acc.withdraw(d("96"))).as("-96 - 5 fee = -101 is beyond the limit").isEqualTo(Result.DECLINED);
        assertThat(acc.withdraw(d("95"))).isEqualTo(Result.OK);
        assertThat(acc.balance()).isEqualByComparingTo("-100.00");
        assertThatThrownBy(() -> acc.withdraw(d("0.001"))).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> acc.deposit(d("-1"))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exercise1_concurrentWithdrawalsRespectTheLimit() throws Exception {
        var acc = new Exercise1OverdraftAccount(d("100"), d("0"));
        acc.deposit(d("100"));
        AtomicInteger ok = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 8; i++) {
            pool.submit(() -> {
                start.await();
                for (int j = 0; j < 100; j++) if (acc.withdraw(d("1")) == Result.OK) ok.incrementAndGet();
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        assertThat(ok.get()).isEqualTo(200);
        assertThat(acc.balance()).isEqualByComparingTo("-100.00");
    }

    @Test
    void exercise2_newestFirstAndStableUnderAppends() {
        var pager = new Exercise2StatementPager();
        for (int i = 1; i <= 5; i++) pager.append("t" + i, BigDecimal.ONE);
        var p1 = pager.page(Optional.empty(), 2);
        assertThat(p1.items()).extracting(Txn::seq).containsExactly(5L, 4L);
        pager.append("t6 arrives while the user scrolls", BigDecimal.TEN);
        var p2 = pager.page(p1.olderCursor(), 2);
        assertThat(p2.items()).as("no duplicate of t4").extracting(Txn::seq).containsExactly(3L, 2L);
        var p3 = pager.page(p2.olderCursor(), 2);
        assertThat(p3.items()).extracting(Txn::seq).containsExactly(1L);
        assertThat(p3.olderCursor()).isEmpty();
    }

    @Test
    void exercise2_rejectsBadCursorsAndSizes() {
        var pager = new Exercise2StatementPager();
        pager.append("t1", BigDecimal.ONE);
        assertThatThrownBy(() -> pager.page(Optional.of("not-base64!"), 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pager.page(Optional.of(Exercise2StatementPager.encode(5).replace('d', 'e')), 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> pager.page(Optional.empty(), 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(pager.page(Optional.empty(), 100).olderCursor()).isEmpty();
    }

    @Test
    void exercise2_concurrentAppendsGiveUniqueSequences() throws Exception {
        var pager = new Exercise2StatementPager();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < 8; i++) pool.submit(() -> { start.await(); for (int j = 0; j < 250; j++) pager.append("x", BigDecimal.ONE); return null; });
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        Set<Long> seen = new HashSet<>();
        Optional<String> cursor = Optional.empty();
        List<Long> order = new ArrayList<>();
        do {
            var page = pager.page(cursor, 100);
            page.items().forEach(t -> { seen.add(t.seq()); order.add(t.seq()); });
            cursor = page.olderCursor();
        } while (cursor.isPresent());
        assertThat(seen).hasSize(2_000);
        assertThat(order).isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }
}
