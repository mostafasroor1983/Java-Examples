package module10.p08_practice;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLongArray;

/**
 * Exercise 2 (contention (تنافس الخيوط على المورد نفسه), striping, false sharing (مشاركة زائفة: متغيرات مستقلة في سطر الذاكرة المؤقتة نفسه)) - a simplified LongAdder for request metrics. Reference solution.
 *
 * <p>One {@code AtomicLong} hit by 16 threads becomes a contention hot spot (مفتاح ساخن يتلقى معظم الحمل) (CAS retries (إعادة المحاولة)). Striping spreads increments
 * over several cells; {@link #sum()} adds them up. Cells are spaced {@code PAD} longs apart in one
 * {@link AtomicLongArray} so neighbouring cells do not share a 64-byte cache line (سطر ذاكرة التخزين المؤقت للمعالج، عادة 64 بايت) (false sharing). The trade-off (مفاضلة بين مزايا وعيوب):
 * {@code sum()} is not an atomic snapshot (لقطة متسقة للحالة في لحظة واحدة) while increments continue, which is fine for metrics and wrong for balances.
 * In production use {@link java.util.concurrent.atomic.LongAdder}; this exercise shows how it works.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code ThreadLocalRandom.current()}: per-thread random numbers without contention.</li>
 *   <li>Bit tricks: {@code >>>} is an unsigned shift; {@code Integer.bitCount}/{@code numberOfLeadingZeros} work on raw bits.</li>
 * </ul>
 */
public final class Exercise2StripedCounter {
    private static final int PAD = 8; // 8 longs = 64 bytes
    private final AtomicLongArray cells;
    private final int stripes;

    public Exercise2StripedCounter(int stripes) {
        if (stripes < 1 || Integer.bitCount(stripes) != 1) throw new IllegalArgumentException("stripes must be a power of two");
        this.stripes = stripes;
        this.cells = new AtomicLongArray(stripes * PAD);
    }

    public void increment() {
        add(1);
    }

    public void add(long x) {
        int stripe = ThreadLocalRandom.current().nextInt(stripes); // a real LongAdder uses a per-thread probe
        cells.addAndGet(stripe * PAD, x);
    }

    /** Not an atomic snapshot under concurrent updates; exact once writers have finished. */
    public long sum() {
        long s = 0;
        for (int i = 0; i < stripes; i++) s += cells.get(i * PAD);
        return s;
    }
}
