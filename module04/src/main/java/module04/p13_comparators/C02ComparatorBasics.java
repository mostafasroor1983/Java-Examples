package module04.p13_comparators;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Lesson 2 (beginner): {@link Comparator}, an order defined OUTSIDE the type.
 *
 * <p>Use a {@code Comparator} when a type has no natural order, or has several useful ones (payments by amount, by
 * time, by merchant (التاجر)). The same comparator can be written three ways; they behave identically:
 * <ol>
 *   <li>an anonymous class (pre-Java 8 style),</li>
 *   <li>a lambda {@code (a, b) -> ...},</li>
 *   <li>a factory: {@code Comparator.comparing(Payment::amount)} (preferred: shortest and hardest to get wrong).</li>
 * </ol>
 *
 * <p>{@code list.sort(cmp)} sorts IN PLACE, so it throws {@code UnsupportedOperationException} on {@code List.of(...)}.
 * {@code stream().sorted(cmp).toList()} returns a new list and leaves the source alone.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Comparator.comparing(keyExtractor)}: orders by a key that is itself {@code Comparable}.</li>
 *   <li>{@code Comparator.naturalOrder()}/{@code reverseOrder()}: natural order and its reverse, as comparators.</li>
 *   <li>{@code List.sort(cmp)}: in-place stable sort; {@code null} means natural order.</li>
 *   <li>{@code Collections.max(c, cmp)}/{@code min}: one pass; throws {@code NoSuchElementException} if empty.</li>
 *   <li>{@code Stream.max(cmp)}: same, but returns {@code Optional} (safe on empty input).</li>
 * </ul>
 */
public final class C02ComparatorBasics {
    private C02ComparatorBasics() {
    }

    /** 1. Anonymous class. */
    public static final Comparator<Payment> BY_AMOUNT_ANONYMOUS = new Comparator<>() {
        @Override
        public int compare(Payment a, Payment b) {
            return a.amount().compareTo(b.amount());
        }
    };

    /** 2. Lambda. */
    public static final Comparator<Payment> BY_AMOUNT_LAMBDA = (a, b) -> a.amount().compareTo(b.amount());

    /** 3. Factory method: preferred. */
    public static final Comparator<Payment> BY_AMOUNT = Comparator.comparing(Payment::amount);

    /** Smallest amount first, as a new list. */
    public static List<Payment> byAmount(Collection<Payment> payments) {
        List<Payment> copy = new ArrayList<>(payments);
        copy.sort(BY_AMOUNT);
        return copy;
    }

    /** Largest amount first: the same comparator, reversed. */
    public static List<Payment> byAmountDescending(Collection<Payment> payments) {
        return payments.stream().sorted(BY_AMOUNT.reversed()).toList();
    }

    /** Throws NoSuchElementException on an empty collection. */
    public static Payment largest(Collection<Payment> payments) {
        return Collections.max(payments, BY_AMOUNT);
    }

    /** Safe on empty input. */
    public static Optional<Payment> largestIfAny(Collection<Payment> payments) {
        return payments.stream().max(BY_AMOUNT);
    }

    /** Natural order of the elements, reversed: Z..A, 9..0. */
    public static List<String> reverseNatural(Collection<String> values) {
        return values.stream().sorted(Comparator.reverseOrder()).toList();
    }
}
