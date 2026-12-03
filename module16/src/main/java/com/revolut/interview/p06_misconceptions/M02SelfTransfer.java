package com.revolut.interview.p06_misconceptions;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Misconception 2: "A transfer to the same account is just a normal transfer."
 *
 * <p><b>Why it fails:</b> a common implementation reads both balances first, then writes both. When
 * {@code from == to}, the second write overwrites the first: the debit (قيد خصم من الحساب) disappears and the account gains the
 * amount out of thin air.
 *
 * <p><b>Fix:</b> validate {@code from != to} up front (and validate positive amounts, existing accounts), and
 * update balances with read-modify-write per account.
 *
 * <p><b>Takeaway:</b> list the edge cases (حالة حدّية نادرة) first: same account, zero/negative amount, unknown account,
 * insufficient funds.
 */
public final class M02SelfTransfer {
    private M02SelfTransfer() {
    }

    /** BAD. */
    public static void badTransfer(Map<String, BigDecimal> balances, String from, String to, BigDecimal amount) {
        BigDecimal fromBalance = balances.get(from);
        BigDecimal toBalance = balances.get(to);
        balances.put(from, fromBalance.subtract(amount));
        balances.put(to, toBalance.add(amount));   // same key: overwrites the debit
    }

    /** GOOD. */
    public static void goodTransfer(Map<String, BigDecimal> balances, String from, String to, BigDecimal amount) {
        if (from.equals(to)) {
            throw new IllegalArgumentException("cannot transfer to the same account");
        }
        balances.merge(from, amount.negate(), BigDecimal::add);
        balances.merge(to, amount, BigDecimal::add);
    }

    public static Map<String, BigDecimal> accounts(String id, String balance) {
        Map<String, BigDecimal> m = new HashMap<>();
        m.put(id, new BigDecimal(balance));
        return m;
    }
}
