package module18.misconceptions;

import java.util.Arrays;

/**
 * Misconception 1 (EJ item 13): "clone() gives me an independent copy."
 *
 * <p><b>Why it fails:</b> {@code Object.clone} is a SHALLOW field-by-field copy. A cloned fee schedule shares
 * the same {@code tiers} array with the original, so changing a tier in the "copy" changes production pricing.
 *
 * <p><b>Fix:</b> a copy constructor (منشئ يأخذ كائناً من النوع نفسه وينسخه) or static factory (دالة إنشاء ثابتة بدل المنشئ) that copies mutable (قابل للتغيير بعد الإنشاء) parts ({@code tiers.clone()}), or make
 * the class immutable (غير قابل للتغيير بعد الإنشاء) so copies are unnecessary.
 *
 * <p><b>Takeaway:</b> avoid {@code Cloneable}; write explicit copy constructors.
 */
public final class M01CloneIsShallow {
    private M01CloneIsShallow() {
    }

    /** BAD. */
    public static final class BadFeeSchedule implements Cloneable {
        public int[] tiersBps;

        public BadFeeSchedule(int... tiersBps) {
            this.tiersBps = tiersBps;
        }

        @Override
        public BadFeeSchedule clone() {
            try {
                return (BadFeeSchedule) super.clone();   // tiersBps array is shared
            } catch (CloneNotSupportedException e) {
                throw new AssertionError(e);
            }
        }
    }

    /** GOOD. */
    public static final class GoodFeeSchedule {
        private final int[] tiersBps;

        public GoodFeeSchedule(int... tiersBps) {
            this.tiersBps = tiersBps.clone();
        }

        public GoodFeeSchedule(GoodFeeSchedule other) {          // copy constructor
            this(other.tiersBps);
        }

        public GoodFeeSchedule withTier(int index, int bps) {
            int[] copy = tiersBps.clone();
            copy[index] = bps;
            return new GoodFeeSchedule(copy);
        }

        public int tier(int index) {
            return tiersBps[index];
        }

        @Override
        public String toString() {
            return Arrays.toString(tiersBps);
        }
    }
}
