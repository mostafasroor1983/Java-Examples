# Module 09: concurrency fundamentals misconceptions

Code: `module09.p09_misconceptions`. Proof: `MisconceptionsTest`. Race tests use a 2-party
`CyclicBarrier` hook placed between "read" and "write", so the bad interleaving happens on every run and
doesn't depend on luck.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `volatile` makes `count++` safe | Two increments, count = 1 | Atomics or locks for read-modify-write |
| 2 | Ignoring `InterruptedException` is fine | Stop requests are lost; shutdown hangs | Rethrow or restore the flag |
| 3 | `thread.run()` runs in a new thread | Runs on the caller, blocking | `start()` / executors |
| 4 | Failures in `submit()` show up | Silently stored in an unread `Future` | Always read futures |
| 5 | `shutdown()` waits | Returns at once; tasks still running | `awaitTermination`, then `shutdownNow` |
| 6 | ThreadLocal ends with the task | Next task sees the previous customer | `remove()` in `finally` |

---

## 1. "volatile makes count++ thread-safe"

**Why the intuition fails.** There are two separate guarantees:

| Guarantee | Meaning | `volatile` | `AtomicLong` / `synchronized` |
|---|---|---|---|
| Visibility | other threads see the latest write | ✅ | ✅ |
| Atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) | read-modify-write happens as one step | ❌ | ✅ |

`count++` is *read → add → write*. Two threads both read 5 and both write 6, so one update is lost.

**Fix.** `count.incrementAndGet()`. Code: `M01VolatileIsNotAtomic`.

## 2. "InterruptedException can be ignored"

**Why the intuition fails.** Interruption is Java's cooperative "please stop". Throwing
`InterruptedException` **clears** the flag, so if you swallow it, nobody further up knows a stop was
requested. `shutdownNow()` and `future.cancel(true)` then have no effect.

```java
catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
```

Code: `M02SwallowedInterrupt`.

## 3. "run() starts a thread"

**Why the intuition fails.** `run()` is a normal method call on the current thread. Only `start()` creates
a thread. Code: `M03RunIsNotStart`.

## 4. "If a submitted task throws, I'll see it"

**Why the intuition fails.** `submit()` wraps the task in a `FutureTask`, which **catches** everything and
stores it. If you never call `get()`, it is never logged.

| Method | Where the exception goes |
|---|---|
| `execute(r)` | the thread's `UncaughtExceptionHandler` (printed by default) |
| `submit(r)` | inside the `Future`, as an `ExecutionException` from `get()` |
| `CompletableFuture.runAsync` | inside the CF; use `exceptionally`/`whenComplete` |

Code: `M04SubmitHidesExceptions`.

## 5. "shutdown() waits for tasks"

**Why the intuition fails.** `shutdown()` = "no new tasks". It returns immediately.

**Fix (graceful shutdown (إيقاف منظم بعد إنهاء العمل الجاري)).** `shutdown()` → `awaitTermination(deadline)` → `shutdownNow()` if needed,
and log what was cancelled. Code: `M05ShutdownDoesNotWait`.

## 6. "A ThreadLocal is cleaned up when the task ends"

**Why the intuition fails.** A ThreadLocal belongs to the *thread*, and pool threads live for the whole
application. MDC (سياق تشخيصي يُضاف تلقائياً لكل سطر سجل) logging context, security context and tenant ids leak into the next request.

**Fix.** `try { CTX.set(x); work(); } finally { CTX.remove(); }`. On Java 21+ consider `ScopedValue`
(module13). Code: `M06ThreadLocalInPools`.

---

## Hard topics, made simple

- **Race condition (حالة تسابق: النتيجة تعتمد على توقيت الخيوط) vs data race.** A *data race* is unsynchronised access to the same variable where at
  least one access is a write. A *race condition* is any bug that depends on timing, and it can happen
  even with perfectly synchronised individual calls (check-then-act). Fixing data races alone does not
  fix race conditions.
- **Why tests pass but production fails.** On a laptop the window between read and write is nanoseconds,
  while in production it includes GC pauses, context switches and more cores. Make races deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل)
  in tests with hooks and barriers, as these examples do.
- **wait/notify rules.** Always call `wait()` inside `while (!condition)` (spurious wakeups (استيقاظ زائف دون إشعار) exist), while
  holding the same lock, and prefer `notifyAll` unless every waiter is interchangeable. In new code use
  `BlockingQueue`, `CountDownLatch` or `Condition` instead.

## Module takeaway

Concurrency needs **atomicity, visibility and ordering**, and every tool gives only some of them.
Choose the tool by which guarantee you need. Always handle interrupts, futures and shutdown explicitly.
