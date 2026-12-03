package com.revolut.buildit.p10_misconceptions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 5: "A ledger (دفتر الأستاذ: السجل المحاسبي للقيود) is a list of entries; each entry updates one balance."
 *
 * <p><b>Why it fails:</b> money is never created or destroyed in double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه) bookkeeping: every transaction's
 * postings (ترحيل: قيد يُسجَّل على حساب في الدفتر) must sum to zero (debits (قيد خصم من الحساب) = credits). A ledger that accepts each posting on its own lets a bug (or a
 * partial failure) record the debit without the credit, and the books no longer balance.
 *
 * <p><b>Fix:</b> accept a TRANSACTION (a list of postings) as one unit, reject it unless it sums to zero, and
 * append all its postings atomically.
 *
 * <p><b>Takeaway:</b> the invariant (ثابت يجب أن يبقى صحيحاً دائماً) "every transaction sums to zero" is checked at the write, not in a report.
 */
public final class M05UnbalancedPostings {
    private M05UnbalancedPostings() {
    }

    public record Posting(String account, BigDecimal amount) {
    }

    /** BAD: postings accepted one by one. */
    public static final class BadLedger {
        public final List<Posting> postings = new ArrayList<>();

        public void post(Posting p) {
            postings.add(p);
        }

        public BigDecimal sum() {
            return postings.stream().map(Posting::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    /** GOOD: balanced transactions only, all-or-nothing. */
    public static final class GoodLedger {
        public final List<Posting> postings = new ArrayList<>();

        public synchronized void record(List<Posting> transaction) {
            BigDecimal sum = transaction.stream().map(Posting::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (transaction.size() < 2 || sum.signum() != 0) {
                throw new IllegalArgumentException("transaction must have >= 2 postings summing to zero, sum=" + sum);
            }
            postings.addAll(transaction);
        }

        public BigDecimal sum() {
            return postings.stream().map(Posting::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }
}
