package module18.ch05;

import java.util.Arrays;

/**
 * Item 27 - Eliminate unchecked warnings.
 *
 * <p>Every unchecked warning is a potential ClassCastException. Eliminate as many as possible; when one is provably
 * safe, suppress it on the SMALLEST scope (a single local variable declaration, never the whole class) and write a
 * comment explaining why it is safe.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Arrays.copyOf}/{@code clone()}: shallow copies (نسخ سطحي: الكائنات الداخلية مشتركة); the usual way to defensively copy arrays.</li>
 *   <li>{@code Objects.checkIndex(i, n)}: throws {@code IndexOutOfBoundsException} unless {@code 0 <= i < n}.</li>
 * </ul>
 */
public final class Item27UncheckedWarnings {
    private Item27UncheckedWarnings() {
    }

    /** A growable buffer of settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) entries backed by Object[]. */
    public static final class Buffer<E> {
        private Object[] items = new Object[2];
        private int size;

        public void add(E e) {
            if (size == items.length) items = Arrays.copyOf(items, size * 2);
            items[size++] = e;
        }

        public E get(int i) {
            java.util.Objects.checkIndex(i, size);
            // Safe: add(E) is the only way elements enter the array, so every element is an E.
            @SuppressWarnings("unchecked") E e = (E) items[i];
            return e;
        }

        public int size() {
            return size;
        }
    }
}
