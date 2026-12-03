package com.revolut.buildit.p10_misconceptions;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Misconception 1: "A hash of the URL is a unique short code."
 *
 * <p><b>Why it fails:</b> a hash maps infinitely many URLs to finitely many codes, so collisions (تصادم: مفتاحان في الخانة نفسها) are guaranteed
 * (birthday paradox: with 32-bit hashes, ~50% chance of a collision after ~77,000 URLs). Java's
 * {@code String.hashCode} collides trivially: {@code "Aa"} and {@code "BB"} have the same hash. The second
 * URL silently overwrites the first, and old links now redirect to the wrong site.
 *
 * <p><b>Fix:</b> generate ids that are unique by construction: a counter (or a DB sequence, or a range of ids per
 * instance) encoded in base62. If you must hash, detect the collision and re-hash with a salt.
 *
 * <p><b>Takeaway:</b> hashes are for spreading, not for identity.
 */
public final class M01HashCodeAsShortCode {
    private M01HashCodeAsShortCode() {
    }

    /** BAD. */
    public static final class BadShortener {
        private final Map<String, String> byCode = new HashMap<>();

        public String shorten(String url) {
            String code = Integer.toHexString(url.hashCode());
            byCode.put(code, url);
            return code;
        }

        public String resolve(String code) {
            return byCode.get(code);
        }
    }

    /** GOOD: counter + base62. */
    public static final class GoodShortener {
        private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
        private final AtomicLong next = new AtomicLong(1);
        private final Map<String, String> byCode = new HashMap<>();

        public synchronized String shorten(String url) {
            String code = base62(next.getAndIncrement());
            byCode.put(code, url);
            return code;
        }

        public synchronized String resolve(String code) {
            return byCode.get(code);
        }

        static String base62(long n) {
            StringBuilder sb = new StringBuilder();
            do {
                sb.append(ALPHABET.charAt((int) (n % 62)));
                n /= 62;
            } while (n > 0);
            return sb.reverse().toString();
        }
    }
}
