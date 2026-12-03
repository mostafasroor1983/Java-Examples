package module13.p07_misconceptions;

import org.junit.jupiter.api.Test;

import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class MisconceptionsTest {

    @Test
    void m01_bad_everyRequestHitsTheDatabaseAtOnce() {
        var db = new M01NoNaturalLimit.Database();
        M01NoNaturalLimit.badHandle(200, db);
        assertTrue(db.maxActive() > 50, "max concurrent queries: " + db.maxActive());
    }

    @Test
    void m01_good_semaphoreLimitsTheDownstream() {
        var db = new M01NoNaturalLimit.Database();
        M01NoNaturalLimit.goodHandle(200, db, 10);
        assertTrue(db.maxActive() <= 10, "max concurrent queries: " + db.maxActive());
    }

    @Test
    void m02_bad_threadLocalCreatesOneObjectPerTask() {
        M02ThreadLocalCache.CREATED.set(0);
        M02ThreadLocalCache.badFormatAll(500);
        assertEquals(500, M02ThreadLocalCache.CREATED.get());
    }

    @Test
    void m02_good_sharedImmutableFormatter() {
        assertEquals(500, M02ThreadLocalCache.goodFormatAll(500));
    }

    @Test
    void m03_bad_virtualThreadsAreAlwaysDaemon() throws InterruptedException {
        Thread t = M03VirtualThreadsAreDaemon.badFireAndForget(() -> { });
        assertTrue(t.isDaemon(), "the JVM will not wait for it");
        assertThrows(IllegalArgumentException.class, () -> Thread.ofVirtual().unstarted(() -> { }).setDaemon(false));
        t.join();
    }

    @Test
    void m03_good_executorCloseWaits() {
        assertEquals(100, M03VirtualThreadsAreDaemon.goodRunAll(100, () -> {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
    }

    @Test
    void m04_bad_threadLocalOutlivesTheRequest() {
        M04ScopedValueIsNotThreadLocal.badHandle("acme", () -> { });
        try {
            assertEquals("acme", M04ScopedValueIsNotThreadLocal.TENANT_TL.get());
        } finally {
            M04ScopedValueIsNotThreadLocal.TENANT_TL.remove();
        }
    }

    @Test
    void m04_good_scopedValueEndsWithTheCall_andNestedRebindIsLocal() {
        AtomicReference<String> inner = new AtomicReference<>();
        AtomicReference<String> afterInner = new AtomicReference<>();
        M04ScopedValueIsNotThreadLocal.goodHandle("acme", () -> {
            ScopedValue.where(M04ScopedValueIsNotThreadLocal.TENANT, "acme-eu")
                    .run(() -> inner.set(M04ScopedValueIsNotThreadLocal.TENANT.get()));
            afterInner.set(M04ScopedValueIsNotThreadLocal.TENANT.get());
        });
        assertEquals("acme-eu", inner.get());
        assertEquals("acme", afterInner.get());
        assertFalse(M04ScopedValueIsNotThreadLocal.TENANT.isBound());
        assertThrows(NoSuchElementException.class, M04ScopedValueIsNotThreadLocal.TENANT::get);
    }
}
