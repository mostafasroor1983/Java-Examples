package module04.p01_basics;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Simple example 9: {@code Collections.synchronizedList}, the old way, and its one rule.
 *
 * <p>Each single call ({@code add}, {@code get}) is locked. But looping over the list is many calls, so you must
 * hold the list's own lock for the whole loop, otherwise another thread's {@code add} can throw
 * {@code ConcurrentModificationException} or the loop sees a half-updated list. Concurrent collections do not
 * need this, which is the main reason to prefer them.
 */
public final class E09SynchronizedWrapper {
    private final List<BigDecimal> amounts = Collections.synchronizedList(new ArrayList<>());

    public void add(BigDecimal amount) {
        amounts.add(amount);                           // single call: already locked
    }

    public BigDecimal total() {
        synchronized (amounts) {                       // the rule: lock the list itself while iterating
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal a : amounts) {
                sum = sum.add(a);
            }
            return sum;
        }
    }
}
