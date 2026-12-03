package module14.p12_misconceptions;

import java.util.List;

/**
 * Misconception 6: "The compiler optimises + in a loop, so string concatenation is free."
 *
 * <p><b>Why it fails:</b> the compiler (since Java 9, via {@code invokedynamic}) optimises a SINGLE
 * expression like {@code a + b + c}. In a loop, each {@code s += line} creates a new String and copies
 * everything built so far: O(n²) characters copied. For a 50,000-line statement that is ~1.25 billion
 * character copies and lots of garbage.
 *
 * <p><b>Fix:</b> {@code StringBuilder} (pre-sized if you know the length) or {@code String.join}/
 * {@code Collectors.joining}.
 *
 * <p><b>Takeaway:</b> concatenation inside a loop is quadratic.
 */
public final class M06StringConcatInLoop {
    private M06StringConcatInLoop() {
    }

    /** BAD: quadratic. */
    public static String badStatement(List<String> lines) {
        String s = "";
        for (String line : lines) {
            s += line + "\n";
        }
        return s;
    }

    /** GOOD: linear. */
    public static String goodStatement(List<String> lines) {
        StringBuilder sb = new StringBuilder(lines.size() * 32);
        for (String line : lines) {
            sb.append(line).append('\n');
        }
        return sb.toString();
    }
}
