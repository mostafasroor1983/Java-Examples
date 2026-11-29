package module07.p03_textblocks;

import java.math.BigDecimal;

/**
 * Text blocks: multi-line literals with incidental indentation stripped; formatted() for templating.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>Text block {@code """..."""} (Java 15): multi-line string, common indentation removed.</li>
 *   <li>{@code "...".formatted(args)} (Java 15): {@code String.format} called on the string itself.</li>
 *   <li>{@code toPlainString()}: the number without scientific notation ({@code 1000}, not {@code 1E+3}).</li>
 * </ul>
 */
public final class TextBlocks {
    private TextBlocks() {
    }

    public static final String STATEMENT_HEADER = """
            Account statement
            =================
            """;

    /** The closing delimiter position controls the indentation baseline. */
    public static String receiptJson(String paymentId, BigDecimal amount, String currency) {
        return """
                {
                  "paymentId": "%s",
                  "amount": "%s",
                  "currency": "%s"
                }
                """.formatted(paymentId, amount.toPlainString(), currency);
    }

    /** `\` at end of line joins lines; `\s` keeps a trailing space. */
    public static String sqlFindPayments() {
        return """
                SELECT id, amount, currency \
                FROM payments \
                WHERE status = ?\s\
                ORDER BY created_at DESC""";
    }

    public static String oldStyle(String paymentId) {
        return "{\n" +
                "  \"paymentId\": \"" + paymentId + "\"\n" +
                "}\n";
    }
}
