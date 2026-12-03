# Module 11: locks, deadlocks and thread-pool misconceptions

Code: `module11.p08_misconceptions`. Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `lock(); work(); unlock();` is fine | One exception locks the account forever | `unlock()` in `finally` |
| 2 | A read lock can be upgraded | Self-deadlock | Release, take write lock, re-check |
| 3 | Lock source, then target | A→B and B→A deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) | Global lock order (by id) |
| 4 | A task may wait on a sub-task in its own pool | Thread-starvation deadlock under load | Separate pools or async composition (التركيب: بناء الكائن من كائنات أخرى) |
| 5 | The pool grows to max before queueing | Unbounded queue ⇒ stuck at core size | Bounded queue or core = max |
| 6 | `synchronized` on any object is private | Shared/interned monitors couple unrelated code | Lock on private final objects |

---

## 1. "lock(); work(); unlock(); is enough"

**Why the intuition fails.** `synchronized` releases on exception and `Lock` does not. One validation
error and every later caller blocks forever.

```java
lock.lock();
try { work(); } finally { lock.unlock(); }   // lock() BEFORE try: if lock() fails, don't unlock
```

Code: `M01UnlockWithoutFinally`.

## 2. "A read lock can be upgraded to a write lock"

**Why the intuition fails.** The write lock waits for *every* reader to leave, including the current
thread. Two threads both trying to upgrade would deadlock each other even without this rule.

**Fix.** Release the read lock, acquire the write lock, **check again** (another writer may have filled the
gap), then write. Downgrading (write → read → release write) is allowed. `StampedLock.tryConvertToWriteLock`
is an alternative. Code: `M02ReadWriteUpgrade`.

## 3. "Lock the source account, then the target"

**Why the intuition fails.** A deadlock needs four conditions (Coffman), and direction-dependent locking
creates the last one:

| Condition | Here | Remove it by |
|---|---|---|
| Mutual exclusion (استبعاد متبادل: خيط واحد فقط في كل مرة) | an account lock has one owner | (needed) |
| Hold and wait | holds `from`, waits for `to` | `tryLock` + back off |
| No preemption | locks can't be taken away | timeouts (مهلة زمنية قصوى) |
| **Circular wait** | T1: A→B, T2: B→A | **always lock in id order** |

Code: `M03LockOrdering`. The BAD test detects the deadlock with `tryLock(timeout)` instead of hanging.

## 4. "A task can wait for a sub-task in the same pool"

**Why the intuition fails.** When every worker is blocked in `get()`, the sub-tasks wait in the queue with
no free thread. With a big pool it only happens at peak load, which makes it hard to reproduce.

**Fix.** Don't block pool threads on work queued to the same pool. Use a separate pool for dependent calls
(a bulkhead (عزل الموارد كحواجز السفينة لمنع انتشار العطل)), or `thenCompose` so no thread waits. Code: `M04NestedSubmitStarvation`.

## 5. "ThreadPoolExecutor starts max threads before queueing"

**The real algorithm for `execute(task)`:**

1. fewer than **core** threads → start a new thread
2. else **queue** it (`offer`)
3. queue full → start a thread up to **max**
4. at max → **reject** (`RejectedExecutionHandler`)

With an unbounded `LinkedBlockingQueue`, step 2 always succeeds, so `max` is ignored.
`Executors.newFixedThreadPool` and Spring's default `ThreadPoolTaskExecutor` both have this behaviour.
Code: `M05PoolGrowth`.

## 6. "synchronized on any object is private" (explained, not coded)

**Why the intuition fails.** `synchronized ("LOCK")`, `synchronized (Boolean.TRUE)` and
`synchronized (Integer.valueOf(1))` lock **shared, interned or cached** objects. Unrelated libraries can
lock the same monitor, causing contention (تنافس الخيوط على المورد نفسه) or deadlocks. `synchronized (this)` lets any caller holding
your object lock it too.

**Fix.** `private final Object lock = new Object();`.

---

## Hard topics, made simple

- **Diagnosing a deadlock.** `jstack <pid>` (or `jcmd <pid> Thread.print`) prints "Found one Java-level
  deadlock" with the cycle. `ThreadMXBean.findDeadlockedThreads()` lets you check it from code or a
  health endpoint.
- **Livelock (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار) vs deadlock vs starvation (تجويع: خيط لا يحصل على المورد أبداً).** In a deadlock, threads are blocked forever. In a livelock,
  threads keep *running* (retrying (إعادة المحاولة)) but make no progress (fix with randomised backoff). In starvation,
  some threads never get the resource (fix with fair locks or bounded work).
- **Sizing pools.** CPU-bound: about the number of cores. Blocking I/O: `cores × (1 + wait/compute)`, capped by
  what the downstream (الخدمة التالية التي نستدعيها) system (DB pool, partner rate limit) accepts. The downstream limit usually decides.

## Module takeaway

Locks must be **released on every path, taken in one global order and never upgraded**. Pools must be
**bounded, separated by dependency and sized by the downstream system**.
