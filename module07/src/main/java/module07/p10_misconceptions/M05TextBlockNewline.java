package module07.p10_misconceptions;

/**
 * Misconception 5: "A text block contains exactly the text I see."
 *
 * <p><b>Why it fails:</b> when the closing {@code """} is on its own line, the block ends with a newline
 * ({@code \n}). That byte is invisible in the editor but part of the string: an HMAC (توقيع بمفتاح سري يثبت سلامة الرسالة ومصدرها) signature over the payload (حمولة الطلب: البيانات المرسلة)
 * (a keyed hash proving the message was not altered) or an exact comparison with an API's response differs.
 * Indentation is also stripped relative to the least-indented line (including the closing delimiter).
 *
 * <p><b>Fix:</b> put the closing {@code """} right after the last character, or end the line with {@code \}
 * (no newline), or call {@code strip()} when trailing whitespace is never meaningful.
 *
 * <p><b>Takeaway:</b> for byte-exact payloads, check the last character of every text block.
 */
public final class M05TextBlockNewline {
    private M05TextBlockNewline() {
    }

    /** BAD: ends with "\n". */
    public static String badPayload() {
        return """
                {"id":"p-1","amount":"10.00"}
                """;
    }

    /** GOOD: no trailing newline. */
    public static String goodPayload() {
        return """
                {"id":"p-1","amount":"10.00"}""";
    }
}
