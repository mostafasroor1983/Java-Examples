package com.revolut.buildit.p07_loadbalancer;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code Math.floorDiv}/{@code floorMod}: round towards negative infinity; {@code floorMod} is never negative for a positive divisor.</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 * </ul>
 */

public final class RoundRobinStrategy implements Strategy {
    private final AtomicInteger counter = new AtomicInteger();

    @Override
    public int pick(List<String> healthy) {
        return Math.floorMod(counter.getAndIncrement(), healthy.size());
    }
}
