package module07.p10_misconceptions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Misconception 4: "var with a diamond infers the type I meant."
 *
 * <p><b>Why it fails:</b> {@code var} takes the type from the right-hand side only. {@code new ArrayList<>()}
 * has nothing to infer from, so it becomes {@code ArrayList<Object>}: the compiler happily accepts a
 * {@code String} next to the {@code BigDecimal} amounts, and summing fails at runtime.
 *
 * <p><b>Fix:</b> either give the type argument ({@code new ArrayList<BigDecimal>()}) or declare the variable
 * type and keep the diamond.
 *
 * <p><b>Takeaway:</b> {@code var} is static typing with inference, not dynamic typing; but {@code var} plus
 * diamond infers {@code Object}.
 */
public final class M04VarInfersObject {
    private M04VarInfersObject() {
    }

    /** BAD: an ArrayList&lt;Object&gt; in disguise. */
    public static List<?> badCollect() {
        var amounts = new ArrayList<>();
        amounts.add(new BigDecimal("10.00"));
        amounts.add("5.00");               // compiles
        return amounts;
    }

    /** GOOD: element type is explicit. */
    public static List<BigDecimal> goodCollect() {
        var amounts = new ArrayList<BigDecimal>();
        amounts.add(new BigDecimal("10.00"));
        // amounts.add("5.00");            // does not compile
        return amounts;
    }
}
