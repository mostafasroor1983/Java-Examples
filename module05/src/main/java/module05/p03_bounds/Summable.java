package module05.p03_bounds;

/**
 * A type that can be added to itself. Used as a recursive bound (قيد نوعي يشير إلى النوع نفسه) ({@code <T extends Summable<T>>}) so generic code can
 * sum money or fees without knowing the concrete type, and without mixing types.
 */
public interface Summable<T> {
    T plus(T other);
}
