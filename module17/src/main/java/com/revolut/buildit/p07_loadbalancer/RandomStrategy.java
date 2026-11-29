package com.revolut.buildit.p07_loadbalancer;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
/**
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code ThreadLocalRandom.current()}: per-thread random numbers without contention (تنافس الخيوط على المورد نفسه).</li>
 * </ul>
 */

public final class RandomStrategy implements Strategy {
    @Override
    public int pick(List<String> healthy) {
        return ThreadLocalRandom.current().nextInt(healthy.size());
    }
}
