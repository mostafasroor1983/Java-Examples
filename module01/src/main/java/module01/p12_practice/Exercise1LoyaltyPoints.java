package module01.p12_practice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Exercise 1 (OCP + strategy) - loyalty points engine. Reference solution.
 *
 * <p>Every purchase earns base points (1 per whole currency unit). On top of that, the SINGLE best applicable bonus rule
 * is added (bonuses do not stack), and the total per purchase is capped. New rules are added by writing a new
 * {@link EarnRule} - the engine never changes (open/closed principle (مفتوح للتوسعة، مغلق للتعديل)).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code signum()}: -1, 0 or 1; the clean test for negative / zero / positive amounts.</li>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class Exercise1LoyaltyPoints {
    private Exercise1LoyaltyPoints() {
    }

    public enum Category { GROCERIES, TRAVEL, FUEL, OTHER }

    public record Purchase(BigDecimal amount, Category category, LocalDate date) {
        public Purchase {
            Objects.requireNonNull(amount);
            Objects.requireNonNull(category);
            Objects.requireNonNull(date);
            if (amount.signum() <= 0) throw new IllegalArgumentException("amount must be positive");
        }

        long wholeUnits() {
            return amount.setScale(0, RoundingMode.DOWN).longValueExact();
        }
    }

    /** Strategy: one bonus rule. */
    public interface EarnRule {
        String name();

        /** Bonus points for the purchase, 0 if the rule does not apply. */
        long bonus(Purchase p);
    }

    public record CategoryMultiplier(Category category, int extraPointsPerUnit) implements EarnRule {
        public String name() { return "x" + (extraPointsPerUnit + 1) + " " + category; }
        public long bonus(Purchase p) { return p.category() == category ? p.wholeUnits() * extraPointsPerUnit : 0; }
    }

    public record WeekendFlatBonus(long points) implements EarnRule {
        public String name() { return "weekend +" + points; }
        public long bonus(Purchase p) {
            DayOfWeek d = p.date().getDayOfWeek();
            return d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY ? points : 0;
        }
    }

    public record Award(long points, String appliedBonus) { }

    public static final class Engine {
        private final List<EarnRule> rules;
        private final long capPerPurchase;

        public Engine(List<EarnRule> rules, long capPerPurchase) {
            this.rules = List.copyOf(rules);
            if (capPerPurchase <= 0) throw new IllegalArgumentException("cap must be positive");
            this.capPerPurchase = capPerPurchase;
        }

        public Award award(Purchase p) {
            long base = p.wholeUnits();
            EarnRule best = null;
            long bestBonus = 0;
            for (EarnRule r : rules) {
                long b = r.bonus(p);
                if (b > bestBonus) {
                    bestBonus = b;
                    best = r;
                }
            }
            return new Award(Math.min(capPerPurchase, base + bestBonus), best == null ? "none" : best.name());
        }
    }
}
