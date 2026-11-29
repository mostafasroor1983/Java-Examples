package module11.p07_practice;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * Exercise 1 (ReentrantReadWriteLock + lock downgrading) - FX rate (سعر صرف العملة) table refreshed when stale. Reference solution.
 *
 * <p>Thousands of readers price payments concurrently (read lock, shared). When the table is older than the TTL (مدة الصلاحية قبل الحذف التلقائي), ONE
 * thread refreshes it from the provider (write lock, exclusive), re-checking staleness after acquiring the write lock
 * (another thread may have refreshed meanwhile). After refreshing it DOWNGRADES: acquires the read lock before releasing
 * the write lock, so it reads the fresh table without another writer slipping in. Upgrading read to write is not
 * supported and would deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر), so the read lock is released before acquiring the write lock.
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code List.copyOf}/{@code Set.copyOf}/{@code Map.copyOf}: immutable (غير قابل للتغيير بعد الإنشاء) copies; reject {@code null}s.</li>
 *   <li>{@code List.of}/{@code Set.of}/{@code Map.of}: immutable; no {@code null}s; {@code Set.of}/{@code Map.of} reject duplicates and have no fixed order.</li>
 *   <li>{@code incrementAndGet()} etc.: atomic {@code ++}/{@code --}/{@code +=} on Atomic* types.</li>
 *   <li>{@code ReadWriteLock}: many readers or one writer; a read lock cannot be upgraded to a write lock.</li>
 * </ul>
 */
public final class Exercise1RateTable {
    private final ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
    private final Supplier<Map<String, BigDecimal>> provider;
    private final Supplier<Instant> clock;
    private final Duration ttl;
    private final AtomicInteger refreshes = new AtomicInteger();
    private Map<String, BigDecimal> rates = Map.of(); // guarded by rw
    private Instant loadedAt = Instant.MIN;           // guarded by rw

    public Exercise1RateTable(Supplier<Map<String, BigDecimal>> provider, Supplier<Instant> clock, Duration ttl) {
        this.provider = Objects.requireNonNull(provider);
        this.clock = Objects.requireNonNull(clock);
        this.ttl = Objects.requireNonNull(ttl);
    }

    private boolean stale() {
        return loadedAt.equals(Instant.MIN) || !clock.get().isBefore(loadedAt.plus(ttl));
    }

    public BigDecimal rate(String pair) {
        rw.readLock().lock();
        try {
            if (!stale()) return require(pair);
        } finally {
            rw.readLock().unlock(); // must release before taking the write lock (no upgrade)
        }
        rw.writeLock().lock();
        try {
            if (stale()) { // re-check: another thread may have refreshed while we waited
                rates = Map.copyOf(provider.get());
                loadedAt = clock.get();
                refreshes.incrementAndGet();
            }
            rw.readLock().lock(); // downgrade: take read lock while still holding write lock
        } finally {
            rw.writeLock().unlock();
        }
        try {
            return require(pair);
        } finally {
            rw.readLock().unlock();
        }
    }

    private BigDecimal require(String pair) {
        BigDecimal r = rates.get(pair);
        if (r == null) throw new IllegalArgumentException("unknown pair " + pair);
        return r;
    }

    public int refreshCount() {
        return refreshes.get();
    }
}
