package module05.p03_bounds;

import java.math.BigDecimal;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code BigDecimal.compareTo}: compares the value; {@code equals} also compares the scale ({@code 2.0} is not equal to {@code 2.00}).</li>
 * </ul>
 */

public record Fee(BigDecimal value) implements Summable<Fee>, Comparable<Fee> {
    @Override
    public Fee plus(Fee other) {
        return new Fee(value.add(other.value));
    }

    @Override
    public int compareTo(Fee o) {
        return value.compareTo(o.value);
    }
}
