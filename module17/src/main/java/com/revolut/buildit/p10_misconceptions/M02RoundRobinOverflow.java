package com.revolut.buildit.p10_misconceptions;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Misconception 2: "counter++ % servers.size() is a correct round robin (الدور الدائري: كل خادم بدوره)."
 *
 * <p><b>Why it fails:</b> after 2^31 requests the {@code int} counter overflows to a negative number, and in Java
 * {@code -7 % 3 == -1}: {@code servers.get(-1)} throws {@code IndexOutOfBoundsException}. At 25k requests/s
 * that is about one day of uptime; the load balancer (موازنة الحمل بين عدة خوادم) then fails on every request.
 *
 * <p><b>Fix:</b> {@code Math.floorMod(counter.getAndIncrement(), size)}, which is always in range even after
 * overflow (تجاوز السعة الرقمية) (or {@code getAndUpdate(i -> (i + 1) % size)} to keep the counter small).
 *
 * <p><b>Takeaway:</b> any ever-increasing int will overflow in production; make the index math overflow-safe.
 */
public final class M02RoundRobinOverflow {
    private M02RoundRobinOverflow() {
    }

    /** BAD. */
    public static final class BadBalancer {
        private final List<String> servers;
        private final AtomicInteger counter;

        public BadBalancer(List<String> servers, int start) {
            this.servers = servers;
            this.counter = new AtomicInteger(start);
        }

        public String next() {
            return servers.get(counter.getAndIncrement() % servers.size());
        }
    }

    /** GOOD. */
    public static final class GoodBalancer {
        private final List<String> servers;
        private final AtomicInteger counter;

        public GoodBalancer(List<String> servers, int start) {
            this.servers = servers;
            this.counter = new AtomicInteger(start);
        }

        public String next() {
            return servers.get(Math.floorMod(counter.getAndIncrement(), servers.size()));
        }
    }
}
