# Module 11 - Locks, Deadlocks and Thread Pools

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `module11`. Domain: account locks, FX cache, reserved balances, settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) workers.

## Overview
When atomics are not enough (several accounts, waiting for a condition, read-mostly caches), you need explicit locks, and
with locks come deadlocks (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر), livelocks (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار), starvation (تجويع: خيط لا يحصل على المورد أبداً) and saturated thread pools (مجموعة خيوط يُعاد استخدامها). This module covers `ReentrantLock`,
read-write and stamped locks, deadlock causes and fixes, livelock, and `ThreadPoolExecutor` sizing and rejection policies. It adds
**`Condition`-based waiting for funds with deadlines (موعد نهائي مطلق لإنهاء العملية)** (`p02_conditions.FundingAwaitAccount`) and **programmatic deadlock
detection** with `ThreadMXBean` (`p05_diagnostics.DeadlockDetector`), proven against a real deadlock in the test.

## Learning objectives
- Choose between `synchronized`, `ReentrantLock`, `ReentrantReadWriteLock` and `StampedLock` with justification.
- Prevent deadlocks (global lock ordering, `tryLock` with timeout (مهلة زمنية قصوى) and jitter (عشوائية في التأخير لمنع تزامن المحاولات)) and *detect* them in a running system.
- Implement condition waiting correctly: `while` loop, `signalAll`, timed and interruptible waits.
- Size a thread pool and choose a bounded queue plus rejection policy for a payment workload.
- Recognise starvation and livelock, and know what fairness costs.

## Prerequisites
- Module09 (threads, executors), module10 (happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر): lock release happens-before subsequent acquire).

## Java version notes
| Feature | Status | Where |
|---|---|---|
| `java.util.concurrent.locks`, `ThreadPoolExecutor` | Java 5+ | everywhere |
| `StampedLock` | Java 8 | `p01_locks.StampedBalance` |
| `ThreadMXBean.findDeadlockedThreads` (monitors + ownable synchronizers) | Java 6+ | `p05_diagnostics` |
| Records | **Java 17** | `p05_diagnostics.DeadlockDetector.DeadlockedThread` |
| Virtual threads (خيوط افتراضية خفيفة تديرها JVM) + `synchronized` pinning (تثبيت الخيط الافتراضي على خيطه الحامل فلا يُحرَّر) (fixed in JDK 24) | Java 21 (preview 19/20) | module13; module compiled with `--release 17` |

## Lock selection
| Lock | Use when | Caveats |
|---|---|---|
| `synchronized` | simple critical sections (المقطع الحرج الذي يحميه القفل), one condition | no timeout, no interruption, no fairness |
| `ReentrantLock` | `tryLock(timeout)`, `lockInterruptibly`, fairness, multiple `Condition`s | must `unlock()` in `finally` |
| `ReentrantReadWriteLock` | read-mostly shared state (FX rate (سعر صرف العملة) cache) | writer starvation (use fair mode), no read->write upgrade, downgrade OK |
| `StampedLock` | very read-heavy with cheap validation (optimistic reads) | not reentrant (قابل لإعادة الدخول: يمكن للخيط نفسه أخذ القفل مرة أخرى), no conditions, never hold across blocking calls |

## BAD vs GOOD
```java
// BAD: lock order follows argument order -> A->B and B->A deadlock
synchronized (from) { synchronized (to) { ... } }
// GOOD 1: global ordering
Account first = from.id.compareTo(to.id) < 0 ? from : to; first.lock.lock(); second.lock.lock(); ...
// GOOD 2: tryLock with timeout + jittered back-off, release everything on failure
if (from.lock.tryLock(5, MILLISECONDS)) { try { if (to.lock.tryLock(5, MILLISECONDS)) { ... } } finally { from.lock.unlock(); } }
```
```java
// BAD: unlock outside finally - an exception leaks the lock forever
lock.lock(); balance = balance.add(amount); lock.unlock();
// GOOD
lock.lock(); try { ... } finally { lock.unlock(); }
```
```java
// BAD: hidden unbounded queue, OOM under load
Executors.newFixedThreadPool(16);
// GOOD
new ThreadPoolExecutor(core, max, 60, SECONDS, new ArrayBlockingQueue<>(1000), namedThreads("settle"), new AbortPolicy());
```

## Deadlock: the four conditions and how we break one
Mutual exclusion (استبعاد متبادل: خيط واحد فقط في كل مرة), hold-and-wait, no pre-emption, circular wait. Lock ordering removes circular wait;
`tryLock` with release removes hold-and-wait. `DeadlockDemo` forces the bad interleaving with latches and proves
detection via `ThreadMXBean.findDeadlockedThreads()` (what `jstack` prints as "Found one Java-level deadlock").
Intrinsic locks (القفل الضمني لكل كائن المستخدم مع synchronized) cannot be interrupted, so the demo threads are daemons.

## Livelock
Threads keep running but make no progress because they react to each other symmetrically
(`LivelockDemo.politeWorkersBad`). Fix with an asymmetric tie-break (lower id wins) or randomised back-off.

## ThreadPoolExecutor decision flow
```
submit -> poolSize < core ? start thread
       -> queue.offer() succeeds ? enqueue
       -> poolSize < max ? start thread          <- only when the queue is FULL
       -> reject (handler)
```
Proven by `ThreadPoolTest.maxThreadsOnlyStartWhenQueueIsFull`: core 1, max 3, queue 2 -> pool stays at 1 until
the 4th task, then grows to 3, then rejects.

### Rejection policies
| Policy | Effect | Payments verdict |
|---|---|---|
| `AbortPolicy` | throw `RejectedExecutionException` | good: explicit load shedding (رفض الحمل الزائد لحماية النظام), map to 503 |
| `CallerRunsPolicy` | caller executes the task | good for batch back-pressure; dangerous on request threads |
| `DiscardPolicy` / `DiscardOldestPolicy` | silent loss | never for money |
| custom | count/metric/dead-letter | good when paired with alerting |

### Sizing
- CPU-bound: `cores + 1`.
- I/O-bound: `cores * utilisation * (1 + wait/compute)`. 8 cores, 90 ms waiting per 10 ms compute -> 80 threads.
- Separate pools per dependency (bulkheads (عزل الموارد كحواجز السفينة لمنع انتشار العطل)) so a slow provider cannot starve settlement.
- Java 21: virtual threads remove most of this arithmetic for I/O (module13).

### Shutdown
`shutdown()` -> `awaitTermination(t)` -> `shutdownNow()` (interrupts) -> `awaitTermination(t)`. Tasks must honour interruption.

## Key Takeaways
- Pick the weakest lock that works; measure before reaching for `StampedLock`.
- Every lock acquisition has a matching `unlock()` in `finally`.
- Never hold a lock while calling out (network, DB, another service) - that is how deadlocks and thread starvation start.
- Impose a global lock order or use `tryLock`; never both styles on the same locks.
- Always configure pools explicitly: bounded queue, named threads, chosen rejection policy, metrics.
- Prefer immutable (غير قابل للتغيير بعد الإنشاء) snapshots (لقطة متسقة للحالة في لحظة واحدة) + `AtomicReference` over `ReadWriteLock` for small read-mostly state.

## Cheat Sheet
| Symptom | Likely cause | Tool |
|---|---|---|
| threads BLOCKED forever | deadlock | `jstack`, `ThreadMXBean.findDeadlockedThreads` |
| 100% CPU, no progress | livelock / spin | thread dump shows RUNNABLE in the same frames |
| latency (زمن الاستجابة) grows, queue grows | pool too small or unbounded queue | `ThreadPoolExecutor.getQueue().size()` metrics |
| `RejectedExecutionException` | pool saturated or shut down | check policy, add bulkhead, shed load |
| `IllegalMonitorStateException` | unlock without lock / wrong thread | review `finally` blocks |

## 10 Interview Q&A
1. **`synchronized` vs `ReentrantLock`?** Same mutual exclusion and memory semantics; `ReentrantLock` adds tryLock/timeouts/interruptibility/fairness/multiple conditions at the cost of explicit unlock.
2. **What is lock reentrancy?** The owning thread can re-acquire the lock; a hold count tracks nesting. Both `synchronized` and `ReentrantLock` are reentrant; `StampedLock` is not.
3. **When is `ReadWriteLock` slower than a plain lock?** Short critical sections with few readers: the bookkeeping outweighs the parallelism. Measure.
4. **Can you upgrade a read lock to a write lock?** Not with `ReentrantReadWriteLock` (deadlock). `StampedLock.tryConvertToWriteLock` can.
5. **How do you detect a deadlock in production?** Thread dump (`jstack`, `jcmd Thread.print`) or `ThreadMXBean.findDeadlockedThreads()` from a health check.
6. **Four conditions for deadlock?** Mutual exclusion, hold and wait, no pre-emption, circular wait. Break any one.
7. **Why does `newFixedThreadPool` risk OOM?** Its `LinkedBlockingQueue` is unbounded; under sustained overload tasks pile up until memory runs out.
8. **When do max threads get created?** Only when the queue rejects the offer, i.e. a bounded queue is full. With an unbounded queue `max` is meaningless.
9. **Which rejection policy for a payment API?** `AbortPolicy` mapped to HTTP 503 with `Retry-After`; never discard.
10. **How do you size an I/O pool?** `cores * utilisation * (1 + wait/compute)`; or use virtual threads and size by downstream (الخدمة التالية التي نستدعيها) capacity instead.

## Exercises for the reader
1. Add fairness to `ReadWriteFxCache` and measure writer wait time under 16 readers.
2. Implement a `Bulkhead` wrapper: one bounded pool per provider, exposing queue depth and rejections as metrics.
3. Convert `DeadlockFixes.transferTryLock` to use `lockInterruptibly` and prove that `shutdownNow` unblocks a stuck transfer.

---

## Production deep dive

### Example 1: `p02_conditions.FundingAwaitAccount`, waiting for funds with a deadline
```java
lock.lockInterruptibly();
try {
    while (balance.compareTo(amount) < 0) {          // ALWAYS a loop
        if (remaining <= 0) return false;              // deadline: no partial debit
        remaining = fundsArrived.awaitNanos(remaining); // releases the lock while waiting
    }
    balance = balance.subtract(amount);
    return true;
} finally { lock.unlock(); }
```
**Why it matters.** Payouts (صرف مبلغ إلى المستفيد), treasury sweeps and margin calls often depend on funds that arrive asynchronously, and they must
proceed before a cut-off or be rejected cleanly.
**Expected behaviour (tested).** A credit that is still insufficient wakes the waiter, which re-checks and waits again. The deadline
returns `false` with no partial debit (قيد خصم من الحساب). With two waiters for different amounts, `signalAll` lets the one that *can* proceed
proceed (`signal` could wake the wrong one and strand the other). Interruption during shutdown throws `InterruptedException`
and leaves the balance unchanged.
**Production caveat.** A blocked thread per pending payout is not durable and does not scale. Persist the payout as
`PENDING_FUNDING` and re-evaluate on a "funds received" event. Use the in-process primitive for short, bounded waits.

### Example 2: `p05_diagnostics.DeadlockDetector`
```mermaid
flowchart LR
    T1[transfer A->B holds A] -->|waits for| B((lock B))
    T2[transfer B->A holds B] -->|waits for| A((lock A))
    B -->|owned by| T2
    A -->|owned by| T1
    W[watchdog: findDeadlockedThreads] -->|cycle found| H[log report, metric, fail health check]
```
**Why it matters.** A deadlocked JVM still accepts TCP connections and may still pass a naive liveness probe, while every
transfer touching those accounts hangs. A watchdog turns a silent outage (انقطاع الخدمة) into an alert and an automatic restart.
**Test.** Two threads take their first lock, meet at a latch (making the deadlock deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل)), then request the other lock.
The detector reports both, with owner names. Interrupting `lockInterruptibly()` breaks the cycle. Threads blocked in `synchronized`
**cannot** be interrupted, which is one more reason to prefer `ReentrantLock` where deadlock recovery matters.
**Note.** The detector sees *every* deadlock in the JVM (this module's `DeadlockDemo` leaves some behind on purpose), so the test
filters by thread name, just as you would correlate with a named pool in production.

## Pool sizing and rejection for payments
| Workload | Size | Queue | Rejection |
|---|---|---|---|
| CPU-bound (fraud (الاحتيال) scoring, crypto) | about #cores | small bounded | `CallerRuns` for natural back-pressure |
| Blocking I/O (DB, PSP calls) | `cores x (1 + wait/compute)`, capped by downstream pool | bounded | `Abort` and return 503 / retry-after |
| Must-not-lose (ledger (دفتر الأستاذ: السجل المحاسبي للقيود) writes) | n/a | **durable** queue (DB/broker), not an executor | n/a |
| Many short I/O tasks on Java 21 | virtual threads + `Semaphore` limit | none | `tryAcquire(timeout)` then fail fast |

## Deadlock, livelock, starvation
| Problem | Symptom | Prevention |
|---|---|---|
| Deadlock | threads BLOCKED forever, CPU idle | global lock order; `tryLock(timeout)`; lock fewer things; DB: same row order |
| Livelock | threads RUNNING, no progress | randomised (jittered) backoff on retry (إعادة المحاولة) |
| Starvation | some requests always slow | fair locks (`new ReentrantLock(true)`, at a throughput (الإنتاجية: عدد العمليات في وحدة الزمن) cost), bounded pools, avoid long critical sections |
| Thread-pool deadlock | tasks wait on tasks queued in the *same* bounded pool | never block on sub-tasks in the same pool; use separate pools or async composition (التركيب: بناء الكائن من كائنات أخرى) |

## Misconceptions (BAD/GOOD, tested)

The intuitive version of each idea below is wrong in a way that compiles and often passes simple tests. Each row has a BAD/GOOD pair in `module11.p08_misconceptions` and a test that shows the BAD version failing. Full explanations, simple examples, fixes and a module takeaway: [misconceptions.md](misconceptions.md).

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `lock(); work(); unlock();` is fine | One exception locks the account forever | `unlock()` in `finally` |
| 2 | A read lock can be upgraded | Self-deadlock | Release, take write lock, re-check |
| 3 | Lock source, then target | A→B and B→A deadlock | Global lock order (by id) |
| 4 | A task may wait on a sub-task in its own pool | Thread-starvation deadlock under load | Separate pools or async composition |
| 5 | The pool grows to max before queueing | Unbounded queue ⇒ stuck at core size | Bounded queue or core = max |
| 6 | `synchronized` on any object is private | Shared/interned monitors couple unrelated code | Lock on private final objects |

## Common pitfalls
- `unlock()` outside `finally`; locking in one method and unlocking in another.
- Holding a lock while calling a remote service, which converts network latency into contention (تنافس الخيوط على المورد نفسه).
- Read lock to write lock "upgrade" with `ReentrantReadWriteLock`: it deadlocks with itself.
- `StampedLock` held across blocking calls, or used reentrantly (it is not reentrant).
- `if` instead of `while` around `await()`; `signal()` when waiters wait for different predicates.
- Unbounded `newFixedThreadPool` queues hiding overload until an OOM.
- Deadlock *within the database* (rows locked in different orders) looks like slow queries in Java. Check the DB's deadlock log.

## Production checklist
- [ ] Multi-resource locking uses one documented global order, or `tryLock` with timeout and jitter.
- [ ] No locks held across I/O. Critical sections are short and measured (JFR lock profiling).
- [ ] Deadlock watchdog plus thread-dump-on-alert are wired into health checks.
- [ ] Pools are bounded, named, monitored (active, queue depth, rejections) and have an explicit rejection policy.
- [ ] Waiting on conditions is bounded by deadlines and interruptible.

---

## Practice exercises
How to practise: copy the acceptance test, delete the reference solution, implement until green, then compare with
`module11.p07_practice`.

### Exercise 1 - Read-mostly FX rate table (`p07_practice.Exercise1RateTable`)
**Scenario.** Thousands of threads price payments from an FX table that must be refreshed from the provider when older than a TTL (مدة الصلاحية قبل الحذف التلقائي),
by exactly one thread, without blocking readers longer than necessary.
**Requirements.**
1. Readers share a read lock; a refresh takes the write lock.
2. Re-check staleness after acquiring the write lock: 64 concurrent readers of a stale table cause **one** refresh.
3. **Downgrade** (acquire read before releasing write) to read the fresh value safely.
4. Never try to upgrade read to write (it deadlocks); stale exactly at `loadedAt + ttl`; unknown pair rejected.
**Hints.** Release the read lock in `finally` before `writeLock().lock()`.
**Acceptance tests.** `PracticeTest#exercise1_refreshOnlyWhenStale`, `#exercise1_manyReadersOneRefresh`.
**Stretch.** Replace the lock with an immutable snapshot plus an `AtomicReference` and a memoized refresh (module04 `FxRateCache`), and compare.

### Exercise 2 - Bounded payment executor (`p07_practice.Exercise2BoundedPaymentExecutor`)
**Scenario.** Payment processing runs on a thread pool. Under overload, payments must be neither silently dropped nor allowed to
exhaust memory.
**Requirements.**
1. `ThreadPoolExecutor` with a bounded `ArrayBlockingQueue` and named daemon threads (`payment-worker-N`).
2. A custom `RejectedExecutionHandler` records rejected payment ids for retry.
3. `shutdownGracefully(timeout)` returns the ids of tasks that never started.
4. With 2 threads and a queue of 3, submitting 10 blocked tasks rejects exactly PAY-6..PAY-10.
**Hints.** Wrap work in a `record PaymentTask(paymentId, work) implements Runnable` so the handler and `shutdownNow()` can identify it.
**Acceptance tests.** `PracticeTest#exercise2_rejectedPaymentsAreRecordedNotLost`, `#exercise2_shutdownReturnsTasksThatNeverStartedAndThreadsAreNamed`.
**Stretch.** Expose active count, queue depth and rejection rate as metrics; persist rejected ids to an outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل) table instead of a list.
