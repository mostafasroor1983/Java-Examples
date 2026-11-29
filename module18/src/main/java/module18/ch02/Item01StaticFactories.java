package module18.ch02;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Currency;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Item 1 - Consider static factory methods (دالة إنشاء ثابتة بدل المنشئ) instead of constructors.
 *
 * <p>Named factories ({@code ofMinor}, {@code parse}, {@code zero}) say what they do, can return cached instances
 * ({@code zero} per currency), can validate and normalise before construction, and can return a subtype or a
 * different implementation later without breaking callers. The constructor is private.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 *   <li>{@code isBlank()} / {@code strip()} (Java 11): empty-or-whitespace check / Unicode-aware {@code trim()}.</li>
 *   <li>{@code setScale(n, RoundingMode)}: fix the number of decimals; without a rounding mode (طريقة التقريب) it throws if digits would be lost.</li>
 *   <li>{@code BigDecimal.valueOf(double)}: uses the double's shortest text; {@code new BigDecimal(0.1)} keeps the binary error.</li>
 *   <li>{@code toPlainString()}: the number without scientific notation ({@code 1000}, not {@code 1E+3}).</li>
 *   <li>{@code Currency.getInstance(code)}: ISO 4217 currency; {@code getDefaultFractionDigits()} gives its decimals (JPY 0, EUR 2).</li>
 *   <li>{@code computeIfAbsent(k, f)}: creates and stores a value only if the key is missing (cache / multimap idiom).</li>
 *   <li>{@code ConcurrentHashMap}: thread-safe (آمن عند الاستخدام من عدة خيوط معاً) map; use {@code compute}/{@code merge}/{@code putIfAbsent} for atomic updates, never get-then-put.</li>
 *   <li>{@code Objects.hash(...)}: easy {@code hashCode}; allocates an array on every call.</li>
 * </ul>
 */
public final class Item01StaticFactories {
    private Item01StaticFactories() {
    }

    public static final class Money {
        private static final Map<Currency, Money> ZEROS = new ConcurrentHashMap<>();
        private final BigDecimal amount;
        private final Currency currency;

        private Money(BigDecimal amount, Currency currency) {
            this.currency = Objects.requireNonNull(currency);
            this.amount = amount.setScale(currency.getDefaultFractionDigits(), RoundingMode.UNNECESSARY);
        }

        /** Named: "100" means 100.00, never 1.00. */
        public static Money of(String amount, String currencyCode) {
            return new Money(new BigDecimal(amount), Currency.getInstance(currencyCode));
        }

        /** Named alternative that a constructor could not express (same parameter types as another overload). */
        public static Money ofMinor(long minorUnits, String currencyCode) {
            Currency c = Currency.getInstance(currencyCode);
            return new Money(BigDecimal.valueOf(minorUnits, c.getDefaultFractionDigits()), c);
        }

        /** Parses "EUR 12.50". */
        public static Money parse(String text) {
            String[] parts = text.strip().split("\\s+");
            if (parts.length != 2) throw new IllegalArgumentException("expected 'CCY amount'");
            return of(parts[1], parts[0]);
        }

        /** Cached: every call returns the same instance per currency (instance control). */
        public static Money zero(String currencyCode) {
            Currency c = Currency.getInstance(currencyCode);
            return ZEROS.computeIfAbsent(c, k -> new Money(BigDecimal.ZERO, k));
        }

        public BigDecimal amount() {
            return amount;
        }

        public Currency currency() {
            return currency;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Money m && amount.equals(m.amount) && currency.equals(m.currency);
        }

        @Override
        public int hashCode() {
            return Objects.hash(amount, currency);
        }

        @Override
        public String toString() {
            return currency.getCurrencyCode() + " " + amount.toPlainString();
        }
    }
}
