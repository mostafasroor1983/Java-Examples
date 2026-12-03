package com.revolut.interview.p06_misconceptions;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Misconception 4: "openAccount(id) with map.put is fine."
 *
 * <p><b>Why it fails:</b> if the id already exists (a retried (إعادة المحاولة) request, a duplicate id from the client),
 * {@code put} replaces the existing account and its balance silently becomes zero. The customer's money is gone
 * and no error was raised.
 *
 * <p><b>Fix:</b> {@code putIfAbsent} and fail (or return the existing account for an idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) retry).
 *
 * <p><b>Takeaway:</b> creation must not overwrite; decide explicitly what a duplicate means.
 */
public final class M04SilentOverwrite {
    private M04SilentOverwrite() {
    }

    /** BAD. */
    public static final class BadBank {
        public final Map<String, BigDecimal> accounts = new ConcurrentHashMap<>();

        public void open(String id) {
            accounts.put(id, BigDecimal.ZERO);
        }
    }

    /** GOOD. */
    public static final class GoodBank {
        public final Map<String, BigDecimal> accounts = new ConcurrentHashMap<>();

        public void open(String id) {
            if (accounts.putIfAbsent(id, BigDecimal.ZERO) != null) {
                throw new IllegalStateException("account already exists: " + id);
            }
        }
    }
}
