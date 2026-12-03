# Module 09 - Concurrency Fundamentals

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `module09`. Domain: settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) workers, balance counters, account transfers, provider call limits.

## Overview
Every payment platform is concurrent: HTTP request threads, settlement workers, schedulers, consumers. This module
builds the fundamentals: thread lifecycle and interruption, `synchronized`/`volatile`/atomics, executors and graceful
shutdown, coordination primitives, and producer-consumer (نمط المنتج والمستهلك عبر طابور). It then adds two failure modes that cause real incidents:
**periodic jobs that die silently** (`p06_scheduling.ResilientScheduler`) and **request context lost or leaked across thread
pools** (`p07_context.*`).

## Learning objectives
- Explain the guarantees of `synchronized` (atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) + visibility), `volatile` (visibility + ordering) and atomics.
- Use executors correctly: `Callable`/`Future`, exceptions, timeouts (مهلة زمنية قصوى), cancellation (الإلغاء), graceful shutdown (إيقاف منظم بعد إنهاء العمل الجاري).
- Coordinate threads with latches, barriers and semaphores, and write deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) concurrency tests.
- Run periodic jobs that survive failures and make those failures visible.
- Propagate (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط) (and clean up) per-request context across thread pools (مجموعة خيوط يُعاد استخدامها).

## Prerequisites
- Core Java. Module01 (domain model). The JMM theory is in module10; locks and pool sizing are in module11.

## Java version notes
| Feature | Status | Where |
|---|---|---|
| `java.util.concurrent` executors, latches, atomics, `LongAdder` | Java 5/8 | everywhere |
| Records | **Java 17** | `p06_scheduling.ResilientScheduler.JobStats` |
| `ExecutorService` implements `AutoCloseable` (`close()` waits) | **Java 19+** | not used: module compiles with `--release 17` |
| Virtual threads (خيوط افتراضية خفيفة تديرها JVM), `ScopedValue` | Java 21 final / 21 preview (19/20 preview/incubator) | module13 |

## Map
| Package | What it proves |
|---|---|
| `p01_threads.ThreadBasics` | start/join, naming, cooperative interruption, `InterruptedException` clears the flag, uncaught handlers, daemon threads |
| `p02_sync.Counters` | `count++` loses updates; `volatile` does not fix it; `synchronized`, `AtomicLong`, `LongAdder` are exact under 8 threads x 50k |
| `p02_sync.VolatileFlag` | the legitimate use of `volatile`: a stop flag |
| `p02_sync.Account` | private lock object, lock ordering for deadlock-free transfers, money conserved under 8 threads |
| `p05_executors.ExecutorDemos` | `invokeAll` order, exceptions via `Future.get`, timeout + `cancel(true)`, graceful shutdown |
| `p04_coordination.Coordination` | `CountDownLatch` start/done gates, `CyclicBarrier` phases with barrier action, `Semaphore` bounded concurrency |
| `p03_producerconsumer.*` | `wait/notifyAll` bounded buffer done right, the broken `if`/`notify` version, poison-pill pipeline with exact totals |

## BAD vs GOOD
```java
// BAD: visibility is not atomicity
private volatile long count; public void increment() { count++; }
// GOOD
private final AtomicLong count = new AtomicLong(); public void increment() { count.incrementAndGet(); }
```
```java
// BAD: if + notify -> stolen wake-ups, spurious wake-ups, overfilled buffer
if (items.isEmpty()) wait(); return items.pollFirst();
// GOOD: while + notifyAll
while (items.isEmpty()) wait(); T item = items.pollFirst(); notifyAll(); return item;
```
```java
// BAD: lock on `this` or a String literal: anyone can lock it, deadlock you, or notify you
synchronized (this) { ... }     synchronized ("LOCK") { ... }
// GOOD
private final Object lock = new Object(); synchronized (lock) { ... }
```
```java
// BAD: two accounts locked in caller order -> A->B and B->A deadlock
synchronized (from.lock) { synchronized (to.lock) { ... } }
// GOOD: global order (by id)
Account first = from.id.compareTo(to.id) < 0 ? from : to; ...
```

## Thread lifecycle in one paragraph
`new` -> `start()` -> RUNNABLE; blocks on monitors (BLOCKED), `wait/join/park` (WAITING / TIMED_WAITING); TERMINATED when `run()` returns or throws.
An uncaught exception kills only that thread and goes to its `UncaughtExceptionHandler`. `interrupt()` sets a flag;
blocking methods throw `InterruptedException` and clear it; CPU loops must poll `isInterrupted()`.

## Executors you should name
| Factory | Queue | Use |
|---|---|---|
| `newFixedThreadPool(n)` | unbounded `LinkedBlockingQueue` | CPU-bound, known parallelism (beware unbounded queue) |
| `newCachedThreadPool()` | `SynchronousQueue`, unbounded threads | short bursty tasks; dangerous under load |
| `newSingleThreadExecutor()` | unbounded | serialise work |
| `newScheduledThreadPool(n)` | delay queue | periodic jobs |
| `new ThreadPoolExecutor(...)` | your choice | production: bounded queue + rejection policy (module11) |

## Key Takeaways
- `synchronized` gives atomicity + visibility; `volatile` gives visibility only; atomics give lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) atomicity for single variables.
- Always `wait()` in a `while` loop and prefer `notifyAll()`.
- Lock on private final objects; order locks globally when you need more than one.
- Submit `Callable`s and call `get()` so exceptions do not vanish; `execute(Runnable)` sends them to the thread handler.
- Shutdown: `shutdown()` -> `awaitTermination()` -> `shutdownNow()` -> `awaitTermination()`.
- Tests: latches for start/finish, exact totals, bounded waits; never `Thread.sleep` as synchronisation.

## Cheat Sheet
| Primitive | One-shot? | Purpose |
|---|---|---|
| `CountDownLatch` | yes | wait for N events |
| `CyclicBarrier` | reusable | N threads meet, optional action |
| `Semaphore` | n/a | limit permits / admission control |
| `Phaser` | reusable, dynamic | advanced phased work |
| `wait/notifyAll` | n/a | condition waiting on an intrinsic lock (القفل الضمني لكل كائن المستخدم مع synchronized) |
| `Condition` | n/a | same with `ReentrantLock` (module11) |

## 10 Interview Q&A
1. **Why does `volatile long count; count++` lose updates?** `++` is read, add, write; two threads can read the same value. Volatile only guarantees each read sees the latest write.
2. **What does `synchronized` guarantee?** Mutual exclusion (استبعاد متبادل: خيط واحد فقط في كل مرة) on the monitor and a happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر) edge between unlock and subsequent lock, so writes are visible.
3. **Why `while` around `wait()`?** Spurious wake-ups (استيقاظ زائف دون إشعار) are allowed by the spec and `notifyAll` wakes threads whose condition may still be false.
4. **`notify` vs `notifyAll`?** `notify` wakes one arbitrary waiter; if it is the wrong kind (a producer when a consumer was needed) the signal is lost. `notifyAll` is safe.
5. **How do you stop a thread?** Interrupt it and have it check `isInterrupted()` / handle `InterruptedException`. `Thread.stop` is removed.
6. **What happens to an exception thrown inside `submit()`?** Captured in the `Future`; rethrown wrapped in `ExecutionException` on `get()`.
7. **Difference between `shutdown` and `shutdownNow`?** `shutdown` stops accepting and drains the queue; `shutdownNow` also interrupts workers and returns queued tasks.
8. **`CountDownLatch` vs `CyclicBarrier`?** Latch counts events and cannot reset; barrier waits for N threads and resets for the next cycle.
9. **Why is `newCachedThreadPool` risky?** Unbounded thread creation under load; prefer a bounded `ThreadPoolExecutor`.
10. **Is `Thread.sleep` a synchronisation tool?** No. It gives no happens-before guarantees and makes tests slow and flaky; use latches/barriers.

## Exercises for the reader
1. Replace `WaitNotifyQueue` internals with `ReentrantLock` + two `Condition`s (`notFull`, `notEmpty`) and keep all tests green.
2. Write a `Phaser`-based version of `phasedSettlement` where workers can leave after phase 1.
3. Add a `Semaphore`-based `RateLimitedProviderClient` with `tryAcquire(timeout)` and test both admit and shed paths.

---

## Production deep dive

### Example 1: `p06_scheduling.ResilientScheduler`, the silent-death trap
```mermaid
sequenceDiagram
    participant S as ScheduledExecutorService
    participant J as FX refresh job
    S->>J: run #1 ok
    S->>J: run #2 throws NPE
    Note over S,J: naive: future completes exceptionally and runs #3..n are SUPPRESSED
    Note over S,J: no log line, prices go stale
    S->>J: guarded: catch, count, report, keep schedule
```
**Why it matters.** From the `scheduleAtFixedRate`/`WithFixedDelay` Javadoc: *"If any execution of the task encounters an
exception, subsequent executions are suppressed."* The exception sits inside a `ScheduledFuture` nobody calls `get()` on.
FX rates (سعر صرف العملة), interest accrual (استحقاق الفائدة تدريجياً) or timeout sweeps stop silently, which is discovered days later in reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك).
**Expected behaviour (tested).** The naive job stops after its first exception (`ExecutionException` visible only via the future).
The guarded job keeps running, and `stats()` exposes `runs`/`failures`, which are what you alert on.
**Trade-offs (مفاضلة بين مزايا وعيوب).** `Error`s are *not* caught: after an `OutOfMemoryError` the JVM state is unknown, so let it crash and restart.
Prefer **fixed delay** for jobs calling external systems; fixed rate "catches up" with bursts after a slow run.
**Distributed caveat.** With three service instances the job runs three times. Singleton jobs (end-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) interest) need
a DB lease/lock (e.g. ShedLock-style row), and the job itself must be idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) per business date.

### Example 2: `p07_context.CorrelationContext` + `ContextPropagatingExecutor`
| Bug | Cause | Consequence |
|---|---|---|
| Lost context | `ThreadLocal` is per thread; pool threads start empty | half the payment flow's logs have no trace id |
| Leaked context | task sets the `ThreadLocal`, never removes it; the thread is reused | customer A's data logged under customer B's trace (privacy + audit (التدقيق) issue) |

The decorator captures the id **on the submitting thread**, sets it on the worker, and restores the worker's previous
state in `finally`. Tests use a single-thread executor so leaks are deterministic and visible.
Alternatives: `ScopedValue` (Java 21 preview, module13), which is immutable (غير قابل للتغيير بعد الإنشاء) and scope-bound so it cannot leak, or
OpenTelemetry context wrappers in production.

## Concurrency bugs and how to debug them
| Symptom | Likely cause | Tooling |
|---|---|---|
| Totals slightly off under load | lost update (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر) (non-atomic read-modify-write) | stress test with exact totals; review compound actions |
| Threads stuck, CPU idle | deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) or waiting on a never-signalled condition | `jstack <pid>`, `jcmd <pid> Thread.print` (look for "Found one Java-level deadlock") |
| Threads busy, no progress | livelock (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار) / spin | repeated thread dumps show changing but useless stacks |
| Some requests always slow | starvation (تجويع: خيط لا يحصل على المورد أبداً) (unfair lock, saturated pool) | pool queue-depth metrics, JFR lock profiling |
| Thread count grows forever | thread leak (executors never shut down, `newCachedThreadPool` under load) | `jcmd Thread.print | grep -c`, JFR thread events |
| Periodic job stopped | exception suppressed the schedule | job run/failure metrics, "last success" timestamp alert |

## Idempotency, ordering and delivery semantics (concepts used throughout modules 04-17)
| Semantics | Meaning | How to get it |
|---|---|---|
| At-most-once (مرة واحدة على الأكثر، وقد يضيع) | may lose messages, never duplicates | fire-and-forget; acceptable for metrics, **not** for payments |
| At-least-once (مرة واحدة على الأقل، وقد يتكرر) | never loses, may duplicate | retries (إعادة المحاولة) + persistence; the default of brokers |
| "Exactly-once (مرة واحدة بالضبط)" (effectively once) | each message's *effect* applied once | at-least-once delivery **plus** idempotent consumer (dedup (إزالة التكرار) by key in the same transaction as the effect) |
| Per-key ordering | events for one account applied in order | single writer per key (partition by account id), see module15 `P17` |

## Misconceptions (BAD/GOOD, tested)

The intuitive version of each idea below is wrong in a way that compiles and often passes simple tests. Each row has a BAD/GOOD pair in `module09.p09_misconceptions` and a test that shows the BAD version failing. Full explanations, simple examples, fixes and a module takeaway: [misconceptions.md](misconceptions.md).

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `volatile` makes `count++` safe | Two increments, count = 1 | Atomics or locks for read-modify-write |
| 2 | Ignoring `InterruptedException` is fine | Stop requests are lost; shutdown hangs | Rethrow or restore the flag |
| 3 | `thread.run()` runs in a new thread | Runs on the caller, blocking | `start()` / executors |
| 4 | Failures in `submit()` show up | Silently stored in an unread `Future` | Always read futures |
| 5 | `shutdown()` waits | Returns at once; tasks still running | `awaitTermination`, then `shutdownNow` |
| 6 | ThreadLocal ends with the task | Next task sees the previous customer | `remove()` in `finally` |

## Common pitfalls
- Swallowing `InterruptedException`, or not restoring the flag.
- Starting threads in constructors (`this` escapes before construction completes).
- `executor.execute(task)` where the exception goes to the uncaught handler and the result is lost; use `submit` + `get`.
- Never shutting down executors, so threads leak and the JVM never exits.
- `Thread.sleep` as synchronisation in tests.
- Periodic tasks without a try/catch; singleton jobs running once per instance.
- `ThreadLocal` without `remove()` on pooled threads.

## Production checklist
- [ ] Every executor is named (thread factory), bounded, monitored and shut down gracefully.
- [ ] Periodic jobs are guarded, emit run/failure/last-success metrics, and are idempotent and leased if singleton.
- [ ] Context (trace id, tenant, user) is propagated explicitly and cleared after use.
- [ ] Concurrency tests use latches and exact invariants (ثابت يجب أن يبقى صحيحاً دائماً), and run repeatedly in CI to catch flakiness.

---

## Practice exercises
How to practise: copy the acceptance test, delete the reference solution, implement until green, then compare with
`module09.p08_practice`.

### Exercise 1 - Concurrency-limited PSP client (`p08_practice.Exercise1ConcurrencyLimitedClient`)
**Scenario.** The payment provider's contract (عقد: ما تضمنه الدالة للمستدعي) allows at most N concurrent connections. Exceeding it gets your merchant (التاجر) account throttled (إبطاء أو تقييد معدل الطلبات).
**Requirements.**
1. At most N calls in flight at any time (measured as the peak).
2. A caller waits at most `maxWait` for a permit, then gets `TooBusyException` (counted).
3. Permits are released even when the provider call throws.
**Hints.** `Semaphore(n, true)`, `tryAcquire(timeout)`, release in `finally`; `AtomicInteger.accumulateAndGet(.., Math::max)` for the peak.
**Acceptance tests.** `PracticeTest#exercise1_neverMoreThanNInFlight`, `#exercise1_rejectsWhenBusyAndReleasesOnFailure`.
**Stretch.** Different limits for authorisations and refunds (استرداد المبلغ للعميل) sharing one global cap.

### Exercise 2 - End-of-day settlement barrier (`p08_practice.Exercise2EndOfDaySettlement`)
**Scenario.** Each region computes its daily subtotal in parallel. The grand total may be published only when every region has
finished, and a single failing region must abort the whole settlement.
**Requirements.**
1. Subtotals computed concurrently; the grand total is computed **once**, by the `CyclicBarrier` action, after all regions arrive.
2. A failing region breaks the barrier (`reset()`), so nobody publishes a partial result: `IllegalStateException("settlement aborted ...")`.
3. Bounded waits: `await(timeout)` ensures termination even for regions that arrive after a reset.
**Hints.** The barrier action runs in the last arriving thread, before the others are released.
**Acceptance tests.** `PracticeTest#exercise2_grandTotalAfterAllRegions`, `#exercise2_oneFailingRegionAbortsTheSettlement`.
**Stretch.** Rewrite with `Phaser` so a late region can be deregistered after a deadline (موعد نهائي مطلق لإنهاء العملية) and reported separately.
