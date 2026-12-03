# Module 13: virtual-thread misconceptions

Code: `module13.p07_misconceptions` (Java 21 with `--enable-preview` for `ScopedValue`).
Proof: `MisconceptionsTest`. Misconceptions 5 and 6 are explained here without code because they depend on
JDK version and hardware rather than on logic you can assert in a unit test.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | Pool size still throttles (إبطاء أو تقييد معدل الطلبات) the DB | 200 requests = 200 concurrent queries | Limit the resource with a `Semaphore` |
| 2 | ThreadLocal caches save work | One "cached" object per task | Share immutable (غير قابل للتغيير بعد الإنشاء) objects |
| 3 | The JVM waits for virtual threads (خيوط افتراضية خفيفة تديرها JVM) | They're always daemon; work is lost on exit | Join, or close the executor |
| 4 | ScopedValue = faster ThreadLocal | No `set`; gone after the call | Do the work inside the scope |
| 5 | Virtual threads make code faster | Only *waiting* gets cheaper | Use for I/O-bound concurrency |
| 6 | Any blocking is fine in a virtual thread | Java 21: `synchronized` + blocking pins the carrier | `ReentrantLock` on 21; JDK 24+ fixes most cases |

---

## 1. "The pool size still limits how hard I hit the database"

**Why the intuition fails.** With platform threads, `newFixedThreadPool(20)` was also, by accident, a limit
of 20 concurrent DB calls. A virtual-thread-per-task executor has no limit, so the database or partner API
receives the whole load at once.

```java
Semaphore permits = new Semaphore(10);          // = what the downstream can take
permits.acquire(); try { db.query(); } finally { permits.release(); }
```

Code: `M01NoNaturalLimit`.

## 2. "A ThreadLocal cache still saves work"

**Why the intuition fails.** The trick of keeping one expensive object per thread relies on threads being
few and reused. Virtual threads are created per task, so the cache has a 0% hit rate.

**Fix.** Share an immutable, thread-safe (آمن عند الاستخدام من عدة خيوط معاً) object (`DateTimeFormatter`, a compiled `Pattern`), or just create
cheap objects locally. Code: `M02ThreadLocalCache`.

## 3. "The JVM waits for my virtual threads"

**Why the intuition fails.** `Thread.ofVirtual()` threads are daemon, and `setDaemon(false)` throws.
When `main` returns, unfinished work is dropped.

**Fix.** `try (var ex = Executors.newVirtualThreadPerTaskExecutor()) { … }`: `close()` waits for every task.
Or `join()`, or `StructuredTaskScope`. Code: `M03VirtualThreadsAreDaemon`.

## 4. "ScopedValue is just a faster ThreadLocal"

| | `ThreadLocal` | `ScopedValue` |
|---|---|---|
| Change it | `set()` any time | only by rebinding for a nested call |
| Lifetime | the thread (leaks in pools) | the `run`/`call`, then unbound automatically |
| Inherited by child threads | copies (`InheritableThreadLocal`) | free, inside `StructuredTaskScope` |
| Cost with millions of threads | one map per thread | cheap |

Code: `M04ScopedValueIsNotThreadLocal`.

## 5. "Virtual threads make my code faster" (explained)

**Why the intuition fails.** A virtual thread runs on a carrier (platform) thread. It makes *waiting*
cheap, because a blocked virtual thread is unmounted and its carrier runs something else. It doesn't make
*computing* faster: CPU-bound work still needs cores, and adding threads only adds scheduling overhead.

**Use virtual threads when:** many concurrent tasks, mostly waiting on I/O (HTTP, DB, queues).
**Don't expect gains for:** hashing (التجزئة: تحويل المفتاح إلى رقم), compression, pricing models or parallel streams. Use a pool sized to
the number of cores for those.

## 6. "Any blocking is fine inside a virtual thread" (explained)

**Why the intuition fails (Java 21–23).** If a virtual thread blocks *while inside `synchronized`*
(or a native frame), it **pins** its carrier, and the carrier can't run other virtual threads. With few
carriers (= cores), a handful of pinned threads (تثبيت الخيط الافتراضي على خيطه الحامل فلا يُحرَّر) stall the whole application.

**Fix.**
- On Java 21–23, use `ReentrantLock` around blocking calls instead of `synchronized`, and find pinning
  with `-Djdk.tracePinnedThreads=full` or the JFR event `jdk.VirtualThreadPinned`.
- Java 24 (JEP 491) removes pinning for `synchronized`. Native calls still pin.

---

## Hard topics, made simple

- **How a virtual thread blocks.** On a blocking call (socket read, `sleep`, `lock`), the JVM saves the
  virtual thread's stack to the heap (الكومة) and frees the carrier. When the I/O is ready, it is put back on any
  free carrier. That's why a million mostly-waiting threads fit in memory.
- **Structured concurrency (تزامن مُهيكل: المهام الفرعية تعيش داخل نطاق أبيها).** `StructuredTaskScope` treats subtasks as a single unit. If one fails, the
  others are cancelled. If the parent is cancelled, so are the children. The scope can't end while a
  child is still running. It is the virtual-thread version of `try/finally` for concurrency.
- **Back-pressure.** Virtual threads don't queue, so overload goes straight downstream (الخدمة التالية التي نستدعيها). Rate limits,
  semaphores and timeouts (مهلة زمنية قصوى) become your primary load control.

## Module takeaway

Virtual threads make **blocking cheap, not work cheap**. Add explicit limits for downstream systems,
stop relying on thread identity (ThreadLocal caches, pools as throttles), and wait for your work explicitly.
