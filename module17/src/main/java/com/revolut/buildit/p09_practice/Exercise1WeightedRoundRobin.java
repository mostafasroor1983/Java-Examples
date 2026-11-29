package com.revolut.buildit.p09_practice;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Exercise 1 (Build It extension) - smooth weighted round robin (الدور الدائري: كل خادم بدوره) across payment providers. Reference solution.
 *
 * <p>Route 50% of traffic to PSP A, 30% to B and 20% to C. The naive approach (A,A,A,A,A,B,B,B,C,C) sends bursts to one
 * provider. The "smooth" algorithm (used by nginx) interleaves: on each pick every backend's current weight grows by its
 * configured weight, the largest current weight wins, and the winner is reduced by the total weight. Over any cycle of
 * {@code totalWeight} picks the ratios are exact, and no backend is hit in long runs. Weight 0 disables a backend.
 * {@code next()} is synchronized: the state update is a compound action over all backends.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 * </ul>
 */
public final class Exercise1WeightedRoundRobin {
    public record Backend(String name, int weight) {
        public Backend {
            Objects.requireNonNull(name);
            if (weight < 0) throw new IllegalArgumentException("weight must be >= 0");
        }
    }

    private final List<Backend> backends;
    private final int[] current; // guarded by this
    private final int totalWeight;

    public Exercise1WeightedRoundRobin(List<Backend> backends) {
        this.backends = List.copyOf(backends);
        this.totalWeight = this.backends.stream().mapToInt(Backend::weight).sum();
        if (totalWeight == 0) throw new IllegalArgumentException("at least one backend needs a positive weight");
        if (this.backends.stream().map(Backend::name).distinct().count() != this.backends.size()) {
            throw new IllegalArgumentException("duplicate backend");
        }
        this.current = new int[this.backends.size()];
    }

    public synchronized String next() {
        int best = -1;
        for (int i = 0; i < current.length; i++) {
            current[i] += backends.get(i).weight();
            if (backends.get(i).weight() > 0 && (best == -1 || current[i] > current[best])) best = i;
        }
        current[best] -= totalWeight;
        return backends.get(best).name();
    }

    public List<String> nextN(int n) {
        List<String> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) out.add(next());
        return out;
    }
}
