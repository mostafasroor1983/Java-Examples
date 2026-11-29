package module07.p09_practice;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Exercise 1 (sealed records + switch + text blocks) - card scheme (شبكة البطاقات مثل Visa وMastercard) event file parser. Reference solution.
 *
 * <p>A daily file from the card scheme contains lines of three kinds:
 * <pre>
 * AUTH,&lt;txnId&gt;,&lt;amount&gt;,&lt;currency&gt;
 * CLEAR,&lt;txnId&gt;,&lt;amount&gt;
 * CHARGEBACK,&lt;txnId&gt;,&lt;reasonCode&gt;
 * </pre>
 * Each kind becomes its own record in a sealed hierarchy (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً). Blank lines and {@code #} comments are skipped; malformed
 * lines are collected with their line number instead of aborting the whole file (one bad line must not block settlement (التسوية: التحويل الفعلي للأموال بين الأطراف)).
 * The summary uses a Java 21 pattern-matching switch with record deconstruction.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code sealed ... permits} (Java 17): only the listed types may extend/implement it, so a switch over it can be exhaustive (شمولية: تغطية كل الحالات الممكنة).</li>
 *   <li>Record pattern (نمط السجل: فحص النوع وتفكيك الحقول معاً) (Java 21): {@code case Type(var a, var b) ->} checks the type and unpacks the record in one step.</li>
 *   <li>Switch expression (Java 14): arrow cases, no fall-through, returns a value ({@code yield} inside a block).</li>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code toPlainString()}: the number without scientific notation ({@code 1000}, not {@code 1E+3}).</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class Exercise1CardEventParser {
    private Exercise1CardEventParser() {
    }

    public sealed interface CardEvent permits Authorisation, Clearing, Chargeback {
        String txnId();
    }

    public record Authorisation(String txnId, BigDecimal amount, String currency) implements CardEvent { }

    public record Clearing(String txnId, BigDecimal amount) implements CardEvent { }

    public record Chargeback(String txnId, String reasonCode) implements CardEvent { }

    public record ParseResult(List<CardEvent> events, List<String> errors) { }

    public static ParseResult parse(String file) {
        List<CardEvent> events = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int lineNo = 0;
        for (String raw : file.lines().toList()) {
            lineNo++;
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] f = line.split(",", -1);
            try {
                events.add(switch (f[0]) {
                    case "AUTH" -> {
                        requireFields(f, 4);
                        yield new Authorisation(f[1], new BigDecimal(f[2]), f[3]);
                    }
                    case "CLEAR" -> {
                        requireFields(f, 3);
                        yield new Clearing(f[1], new BigDecimal(f[2]));
                    }
                    case "CHARGEBACK" -> {
                        requireFields(f, 3);
                        yield new Chargeback(f[1], f[2]);
                    }
                    default -> throw new IllegalArgumentException("unknown record type");
                });
            } catch (IllegalArgumentException e) { // NumberFormatException is an IllegalArgumentException
                errors.add("line " + lineNo + ": " + (e instanceof NumberFormatException ? "invalid amount" : e.getMessage()));
            }
        }
        return new ParseResult(List.copyOf(events), List.copyOf(errors));
    }

    private static void requireFields(String[] f, int n) {
        if (f.length != n) throw new IllegalArgumentException("expected " + n + " fields, got " + f.length);
        for (String s : f) if (s.isBlank()) throw new IllegalArgumentException("empty field");
    }

    /** Java 21: exhaustive switch with record patterns; no default, so a new event type forces an update here. */
    public static String describe(CardEvent e) {
        Objects.requireNonNull(e);
        return switch (e) {
            case Authorisation(var id, var amount, var ccy) -> "auth " + id + " " + amount.toPlainString() + " " + ccy;
            case Clearing(var id, var amount) when amount.signum() < 0 -> "refund clearing " + id;
            case Clearing(var id, var amount) -> "clearing " + id + " " + amount.toPlainString();
            case Chargeback(var id, var reason) -> "chargeback " + id + " reason " + reason;
        };
    }
}
