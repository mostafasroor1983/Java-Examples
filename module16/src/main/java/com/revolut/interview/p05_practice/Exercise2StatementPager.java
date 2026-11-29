package com.revolut.interview.p05_practice;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Exercise 2 (kata) - newest-first statement pagination (تقسيم النتائج إلى صفحات) with an opaque cursor (مؤشر يحدد موضع الصفحة التالية). Reference solution.
 *
 * <p>The app shows the latest transactions first and loads older ones on scroll. Offset pagination ("page 2 = items
 * 20..39") shifts when new transactions arrive, so the user sees duplicates. Each transaction gets a monotonically
 * increasing sequence number; the cursor encodes "older than sequence N" (Base64, so clients treat it as opaque).
 * Appends are thread-safe (آمن عند الاستخدام من عدة خيوط معاً); a malformed or tampered cursor is rejected.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code orElse(v)} always evaluates {@code v}; use {@code orElseGet(supplier)} for expensive defaults.</li>
 * </ul>
 */
public final class Exercise2StatementPager {
    public record Txn(long seq, String description, BigDecimal amount) { }

    public record Page(List<Txn> items, Optional<String> olderCursor) { }

    private final List<Txn> txns = new ArrayList<>(); // guarded by this, ascending seq
    private long nextSeq = 1;                        // guarded by this

    public synchronized Txn append(String description, BigDecimal amount) {
        Txn t = new Txn(nextSeq++, Objects.requireNonNull(description), Objects.requireNonNull(amount));
        txns.add(t);
        return t;
    }

    public synchronized Page page(Optional<String> cursor, int size) {
        if (size < 1 || size > 100) throw new IllegalArgumentException("size must be 1..100");
        long olderThan = cursor.map(Exercise2StatementPager::decode).orElse(Long.MAX_VALUE);
        List<Txn> out = new ArrayList<>(size);
        int i = txns.size() - 1;
        while (i >= 0 && txns.get(i).seq() >= olderThan) i--; // skip newer items (could binary search)
        for (; i >= 0 && out.size() < size; i--) out.add(txns.get(i));
        boolean more = i >= 0;
        return new Page(List.copyOf(out), more ? Optional.of(encode(out.get(out.size() - 1).seq())) : Optional.empty());
    }

    static String encode(long seq) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(("v1:" + seq).getBytes(StandardCharsets.UTF_8));
    }

    static long decode(String cursor) {
        try {
            String s = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            if (!s.startsWith("v1:")) throw new IllegalArgumentException("invalid cursor");
            long seq = Long.parseLong(s.substring(3));
            if (seq < 1) throw new IllegalArgumentException("invalid cursor");
            return seq;
        } catch (IllegalArgumentException e) { // Base64 errors and NumberFormatException are IllegalArgumentExceptions
            throw new IllegalArgumentException("invalid cursor", e);
        }
    }
}
