# Module 04 - Concurrent Collections

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `module04`. Domain: balances, idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة), payment event pipelines, fraud (الاحتيال) rules, rate limiting (تحديد المعدل: حد لعدد الطلبات في فترة).

## Overview
Concurrent collections are the workhorses of in-memory financial infrastructure: balance caches, idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) stores,
event queues, retry (إعادة المحاولة) schedulers and rate limiters. This module shows what each collection guarantees (per-call atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ),
weakly consistent iteration, blocking and back-pressure), what it does **not** guarantee (atomic *sequences* of calls,
consistent multi-key snapshots (لقطة متسقة للحالة في لحظة واحدة), durability, cross-JVM safety), and how to close those gaps. New production-style examples:
a **`DelayQueue` retry scheduler**, a **double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه) ledger (دفتر الأستاذ: السجل المحاسبي للقيود) with consistent snapshots**, and a **stampede-proof FX rate (سعر صرف العملة) cache**.

## Learning objectives
- Use `ConcurrentHashMap` atomic operations (`compute*`, `merge`, `putIfAbsent`, `replace(k, old, new)`) correctly.
- Explain weak consistency of CHM iteration, `size()` and bulk operations, and know when a lock is still needed.
- Build producer-consumer (نمط المنتج والمستهلك عبر طابور) and delayed-retry workflows with bounded `BlockingQueue`s and `DelayQueue`.
- Memoize (حفظ نتيجة الحساب لإعادة استخدامها) expensive loads without stampedes, cached failures or long work inside a bin lock.
- Decide when an in-memory structure is not enough and a database entry, row lock or partitioned single writer is required.

## Prerequisites
- Module09 (threads, `synchronized`, executors) and module10 (happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر)). Module03 for single-threaded collections.

## Java version notes
| Feature | Status | Where |
|---|---|---|
| `java.util.concurrent` collections, `LongAdder`, `CompletableFuture` | Java 8+ | all packages |
| Records, pattern matching for `instanceof` | **Java 17** | `p10_ledger`, `p07_cache`, `p09_delay` |
| `Thread.ofPlatform()` builder | **Java 21** final (preview in 19/20) | `p05_queues.PaymentEventPipeline`, `p09_delay.PaymentRetryScheduler` |
| Module compiled with `--release 21` | build setting | replace `Thread.ofPlatform()` with `new Thread(...)` to run on 17 |

## Start here: simple examples (`p01_basics`)
One short class per collection, each showing its everyday use. Read these first; the rest of the module (and the
[misconceptions deep dive](misconceptions_deep_dive.md)) shows where each one breaks.

| Example | Collection | Everyday use | Key call |
|---|---|---|---|
| `E01ConcurrentHashMapBasics` | `ConcurrentHashMap` | count payments per merchant (التاجر); keep the first FX rate | `merge`, `putIfAbsent` |
| `E02CopyOnWriteListeners` | `CopyOnWriteArrayList` | listeners; one may unsubscribe while being notified | loop over a snapshot |
| `E03BlockingQueuePipeline` | `ArrayBlockingQueue` | producer thread hands payments to a consumer thread | `put` waits when full, `take` waits when empty |
| `E04ConcurrentLinkedQueueAudit` | `ConcurrentLinkedQueue` | many threads append audit events, one drains | `add`, `poll` (never blocks) |
| `E05ConcurrentSkipListOrderBook` | `ConcurrentSkipListMap` | sorted price levels written concurrently | `firstEntry`, `headMap` |
| `E06ConcurrentSetDedup` | `ConcurrentHashMap.newKeySet()` | process each event id once | `add` returns false for duplicates |
| `E07AtomicCounters` | `AtomicLong`, `LongAdder` | unique ids; a "processed" metric | `incrementAndGet`, `increment`/`sum` |
| `E08PriorityBlockingQueueUrgent` | `PriorityBlockingQueue` | urgent payments first, FIFO within a priority | comparator + sequence number |
| `E09SynchronizedWrapper` | `Collections.synchronizedList` | the old way, and its rule | `synchronized (list)` around loops |

```java
// count from many threads: one atomic call, no lost updates
counts.merge(merchant, 1L, Long::sum);

// process each event once: add() tells you if you were first
if (processed.add(eventId)) { handle(event); }

// hand-off with backpressure: put() waits while the queue is full
queue.put(payment);           // producer
String p = queue.take();      // consumer, waits while empty
```

## The one rule
**A thread-safe (آمن عند الاستخدام من عدة خيوط معاً) collection makes each *call* atomic, not your *sequence* of calls.**
`map.get(k)` followed by `map.put(k, v+1)` is a race on `ConcurrentHashMap` exactly as on `HashMap`;
the only difference is that CHM will not corrupt its internal structure.

## BAD vs GOOD
```java
// BAD - module04.p03_chm.BrokenBalanceStore: check-then-act on CHM
BigDecimal current = balances.get(id);
balances.put(id, current.add(amount));      // lost update
```
```java
// GOOD - module04.p03_chm.BalanceStore
balances.merge(id, amount, BigDecimal::add);                 // atomic credit
balances.computeIfPresent(id, (k, bal) -> {                   // atomic debit with invariant
    if (bal.compareTo(amount) < 0) throw new InsufficientFundsException(...);
    return bal.subtract(amount);
});
balances.replace(id, expected, newValue);                     // CAS-style optimistic update
```

## What is in the module
| Package | Class | Lesson |
|---|---|---|
| `p03_chm` | `BalanceStore` | `putIfAbsent`, `merge`, `computeIfPresent`, `replace(k,old,new)` retry loop; `values()` is weakly consistent |
| `p03_chm` | `BrokenBalanceStore` | get+put loses updates (test shows total <= expected) |
| `p06_idempotency` | `IdempotencyCache` | `compute` claims the key once; TTL (مدة الصلاحية قبل الحذف التلقائي) + lazy/eager purge; 32 concurrent callers run the operation once |
| `p05_queues` | `PaymentEventPipeline` | `ArrayBlockingQueue` back-pressure (`put` blocks, `offer(timeout)` reports), poison pill (رسالة إيقاف خاصة تُنهي المستهلك) shutdown; `ConcurrentLinkedQueue` never blocks |
| `p04_cow` | `FraudRuleRegistry` | `CopyOnWriteArrayList`: snapshot iteration, writes copy the array, read-mostly only |
| `p02_races` | `LostUpdateDemo` | HashMap vs CHM get+put vs `merge` vs `LongAdder` |
| `p08_ratelimiter` | `SlidingWindowRateLimiter` | per-key timestamp deque + CHM; exact limit under 16 threads |
| `p01_basics` | `E01`-`E09` | simple examples: one collection per class, everyday use (start here) |
| `p11_misconceptions` | `M01`-`M10` | ten misconceptions, each with a BAD and a GOOD version and a deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) race test; see [misconceptions_deep_dive.md](misconceptions_deep_dive.md) |
| `p13_comparators` | `C01`-`C12` | Comparators from beginner to advanced: natural order, `comparing`/`thenComparing`, nulls, locale text, custom ranks, the contract (عقد: ما تضمنه الدالة للمستدعي), sorted collections and priority queues; see [comparators.md](comparators.md) |

## Rate limiter design notes
- **Fixed window (نافذة زمنية ثابتة تبدأ من جديد كل فترة)** - cheap, but allows 2x burst at the boundary.
- **Sliding log** (this module) - exact, O(limit) memory per key, O(evictions) per call.
- **Sliding counter / token bucket (دلو الرموز: رصيد يُعاد ملؤه بمعدل ثابت)** - O(1) memory, approximate; see module15 P07 and module17.
- Per-key `synchronized(deque)` keeps contention (تنافس الخيوط على المورد نفسه) local; the CHM only guards the key -> deque mapping.
- `purgeIdleKeys()` matters: without it the map grows with every customer id ever seen.

## Key Takeaways
- Use `compute*/merge/putIfAbsent/replace` for compound actions; never get-then-put.
- Functions passed to `compute*` must be short, side-effect-free (أثر جانبي: تغيير حالة خارج الدالة) and must **not** touch the same map (deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) / `IllegalStateException: Recursive update`).
- `size()`, `isEmpty()`, iteration on CHM are weakly consistent; fine for monitoring, not for money.
- Bounded blocking queues give back-pressure; unbounded ones trade it for an OOM risk.
- `CopyOnWriteArrayList` for listeners/rules; `Collections.synchronizedList` or a lock for write-heavy lists.
- `LongAdder` beats `AtomicLong` under heavy contention for counters you only read occasionally.

## Cheat Sheet
| Need | Pick |
|---|---|
| Concurrent map | `ConcurrentHashMap` (never `Hashtable`/`synchronizedMap` for throughput (الإنتاجية: عدد العمليات في وحدة الزمن)) |
| Sorted concurrent map | `ConcurrentSkipListMap` |
| Bounded producer/consumer | `ArrayBlockingQueue` / `LinkedBlockingQueue(capacity)` |
| Lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) unbounded queue | `ConcurrentLinkedQueue` |
| Hand-off | `SynchronousQueue` |
| Delayed delivery | `DelayQueue` |
| Read-mostly list/set | `CopyOnWriteArrayList` / `CopyOnWriteArraySet` |
| Hot counter | `LongAdder` |

## 10 Interview Q&A
1. **How does CHM achieve thread safety in Java 8+?** CAS on bin heads for inserts into empty bins, `synchronized` on the first node of a non-empty bin, no global lock; reads are lock-free volatile reads.
2. **Why can't you `put(k, get(k)+1)` on CHM?** Two separate atomic operations; a writer may interleave. Use `merge`.
3. **Can `computeIfAbsent` deadlock?** Yes if the mapping function modifies the same map (recursive update) or blocks for long - it holds the bin lock.
4. **Is `size()` accurate on CHM?** It is an estimate under concurrent modification (تعديل المجموعة أثناء التكرار عليها) (uses `LongAdder`-style counter cells).
5. **BlockingQueue `put` vs `offer` vs `add`?** `put` blocks, `offer` returns false (or times out), `add` throws when full.
6. **How do you stop consumers cleanly?** Poison pill per consumer, or interrupt + `take()` throws `InterruptedException`.
7. **When is `CopyOnWriteArrayList` wrong?** Frequent writes or large lists: each write is O(n) allocation.
8. **Sliding window (نافذة منزلقة تتحرك مع الزمن) vs token bucket (خانة في جدول التجزئة)?** Sliding log is exact but O(limit) memory; token bucket is O(1) and allows controlled bursts.
9. **How do you make an idempotent payment endpoint?** Client sends an idempotency key; server claims it atomically (`compute`/`putIfAbsent` or a DB unique constraint (قيد تفرّد يمنع تكرار القيمة في قاعدة البيانات)) and returns the stored response for retries.
10. **`LongAdder` vs `AtomicLong`?** `AtomicLong` CAS-spins on one cell; `LongAdder` stripes across cells and sums on read. Prefer `LongAdder` for write-heavy counters.

## Exercises for the reader
1. Add a `transfer(from, to, amount)` to `BalanceStore` that is atomic across two keys (hint: lock ordering or a two-phase reserve).
2. Make `IdempotencyCache` store in-flight markers so a second caller waits on a `CompletableFuture` instead of blocking inside `compute`.
3. Replace the deque in `SlidingWindowRateLimiter` with a fixed-size ring buffer and measure the allocation difference.

---

## Production deep dive

### Example 1: `p09_delay.PaymentRetryScheduler` (`DelayQueue`)
```mermaid
sequenceDiagram
    participant API as Payment API
    participant Q as DelayQueue
    participant W as retry worker
    participant PSP as Payment provider
    API->>Q: put(attempt 1, due = now + base)
    W->>Q: take() blocks until head is due
    Q-->>W: RetryTask(attempt 1)
    W->>PSP: submit(idempotencyKey)
    PSP-->>W: 503
    W->>Q: put(attempt 2, due = now + 2 x base)
    Note over W,Q: after maxAttempts the task goes to the dead letters
```
**Why it matters.** Downstream (الخدمة التالية التي نستدعيها) rails (card schemes (شبكة البطاقات مثل Visa وMastercard), SEPA (منطقة المدفوعات الموحدة باليورو) gateways, PSPs) have transient outages (انقطاع الخدمة). One worker thread plus a
`DelayQueue` serves thousands of pending retries without a sleeping thread per payment.
**Expected behaviour.** Backoff (التراجع الزمني) is `base x 2^(attempt-1)` capped (مقيداً بحد أقصى) at `maxDelay` (no overflow (تجاوز السعة الرقمية) at large attempt numbers). A throwing
submitter does not kill the worker. Exhausted tasks (المهام المستنفدة للمحاولات) land in `deadLetters()`. `shutdown()` *returns* pending tasks for persistence.
**Failure scenarios.**
- *JVM crash:* every pending retry is lost. Production stores `next_attempt_at` in a DB row (polled with `SKIP LOCKED`) or uses a broker with delayed redelivery.
- *Non-idempotent downstream:* a timeout (مهلة زمنية قصوى) does not mean failure. The first attempt may have succeeded, so the same idempotency key is sent on every attempt.
- *Thundering herd (اندفاع جماعي: طلبات كثيرة في اللحظة نفسها):* many payments failing at the same instant retry at the same instant. Add jitter (عشوائية في التأخير لمنع تزامن المحاولات) (module12 `AsyncRetry`).
**Gotcha.** `DelayQueue.drainTo` only moves **expired** elements, so `shutdown()` iterates and removes instead.

### Example 2: `p10_ledger.InMemoryDoubleEntryLedger`
**Why it matters.** Double-entry bookkeeping makes errors *detectable*: the sum of all balances is constant, and each account's
entries explain its balance. A concurrency bug shows up as a broken invariant (ثابت يجب أن يبقى صحيحاً دائماً) rather than a silently wrong number.

| Concern | Mechanism | Why not just CHM? |
|---|---|---|
| Atomic two-account update | per-account `ReentrantLock`, acquired in id order | `compute` is atomic for **one** key only |
| No deadlock A->B vs B->A | global lock ordering | n/a |
| Consistent snapshot of all balances | `ReentrantReadWriteLock`: transfers take read, snapshot takes write | CHM iteration may see the debit (قيد خصم من الحساب) without the credit |
| Duplicate submissions | `putIfAbsent(ref)` claim; released on business failure | n/a |

**Tests prove:** 12 threads x 2,000 random transfers across overlapping accounts finish (no deadlock), money is conserved,
no account goes negative, every account's entries explain its balance, and an auditor (التدقيق) thread taking snapshots *during* the
traffic never sees an inconsistent total. Sixty-four concurrent submissions of the same reference post exactly once.
**Trade-offs (مفاضلة بين مزايا وعيوب).** The snapshot pauses writers briefly (fine for periodic audits, not for per-request reads). A duplicate that
arrives while the original is still in flight (الطلب الأصلي قيد التنفيذ (in flight)) gets `DUPLICATE` even if the original later fails, so clients should query the status
rather than assume success.

### Example 3: `p07_cache.FxRateCache` (memoizer)
**Why it matters.** At market open, hundreds of quote requests hit a cold cache simultaneously. Without a memoizer each one
calls the rate provider (a stampede (تدافع: طلبات كثيرة تعيد حساب القيمة نفسها معاً)), which can trip its rate limit and take pricing down.
**Mechanism.** `compute` atomically installs a `CompletableFuture`; the winner loads **outside** the bin lock; all others
`join()` the same future. Failures are removed with `remove(key, entry)` (only *our* entry), so they are not cached for the TTL.
**Edge cases (حالة حدّية نادرة).** An entry is stale exactly at `loadedAt + ttl`. `invalidate` supports push updates. A quote shown to a customer
must carry its own quote id and expiry, so the executed rate equals the quoted rate even if the cache refreshes meanwhile.

## When a concurrent collection is NOT enough
| Requirement | In-memory tool | What production needs |
|---|---|---|
| Atomic update of one key in one JVM | CHM `compute`/`merge` | same, or a DB conditional `UPDATE ... WHERE balance >= ?` |
| Atomic update of several keys | ordered locks (this module) | one DB entry; row locks in a fixed order |
| Survive a restart | nothing | DB / log / broker persistence |
| Several service instances | nothing: each JVM has its own map | DB constraints, partitioned single writer (Kafka key = account), or a lease-based distributed lock **with fencing tokens (رمز تسييج متزايد يرفض الكاتب القديم)** |
| Exactly-once (مرة واحدة بالضبط) effect | `putIfAbsent` claim | unique constraint on the idempotency key + transactional outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل); consumers deduplicate |
| Audit trail (سجل تدقيق لا يُعدَّل) | in-memory entry list | append-only (إلحاق فقط: لا تعديل ولا حذف) ledger table, immutable (غير قابل للتغيير بعد الإنشاء) and retained per regulation |

> An in-memory Java structure **never** guarantees consistency across processes or machines. Treat every class in this
> module as a building block *inside* one node, behind a durable source of truth.

## Misconceptions deep dive
[misconceptions_deep_dive.md](misconceptions_deep_dive.md) covers how ConcurrentHashMap, CopyOnWriteArrayList, the
blocking queues and ConcurrentSkipListMap work inside, then ten misconceptions that trip up senior engineers, each as
misconception, production reality, fix (Java, Spring and database), edge cases and a deterministic proof in
`p11_misconceptions`, and ends with a "mental model shift" table and a pre-ship checklist.

## Comparators deep dive
[comparators.md](comparators.md) walks through 12 lessons in `p13_comparators`, from `Comparable` and
`Comparator.comparing` to the comparator contract, consistency with `equals`, FIFO tie-breaking in
`PriorityBlockingQueue`, mutable sort keys, top-N heaps and a comparator built from a user's sort request.
Each lesson has a nested test class in `ComparatorsTest`.

## Common pitfalls
- `get` then `put` on CHM (lost update (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر)); `containsKey` then `put` (double insert).
- Long or blocking work (HTTP, DB) inside `compute`/`computeIfAbsent`: it holds the bin lock and stalls unrelated keys.
- Modifying the same map inside its own `compute` function: `IllegalStateException: Recursive update`, or a livelock (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار).
- Treating `size()`, `isEmpty()` or iteration totals as exact for accounting.
- Unbounded `LinkedBlockingQueue` / `ConcurrentLinkedQueue` as a work queue: no back-pressure, ending in an OOM.
- `CopyOnWriteArrayList` for write-heavy data: O(n) copy per write.
- Caching exceptions in a memoizer; never expiring entries (stale FX rates, memory leak (تسرب الذاكرة: كائنات لا تُحرَّر)).
- Retrying money movement without an idempotency key.

## Production checklist
- [ ] Every compound action is a single atomic call or guarded by an explicit lock.
- [ ] Multi-key invariants use ordered locking (or the DB), and tests assert the invariant under contention.
- [ ] Queues are bounded; the rejection or back-pressure behaviour is defined and monitored (queue depth metric).
- [ ] Retry state is persisted; retries are bounded, backed off with jitter and idempotent; dead letters are alerted on.
- [ ] Caches have TTL plus invalidation, do not cache failures, and expose hit/miss/load-time metrics.
- [ ] Documentation states clearly which guarantees are per-JVM and which come from the database or broker.

---

## Practice exercises
How to practise: copy the acceptance test, delete the reference solution, implement until green, then compare with
`module04.p12_practice`.

### Exercise 1 - Per-card daily spend limit (`p12_practice.Exercise1DailySpendTracker`)
**Scenario.** Card authorisations (تفويض البطاقة: حجز المبلغ مؤقتاً قبل التحصيل) run on many threads. Each card may spend at most N per day. "Read spent, check, write back" lets
two concurrent authorisations both pass and overspend.
**Requirements.**
1. Key = `record CardDay(cardToken, day)`.
2. `tryAuthorise` checks and records **atomically** (one `compute` call); a rejection records nothing (and creates no entry).
3. `release` (reversal (عكس القيد بقيد مقابل بدلاً من حذفه)) never goes below zero and removes the entry at zero.
4. `purgeBefore(today)` removes old days.
5. 16 threads x 500 authorisations of 1 against a limit of 1,000 approve exactly 1,000.
**Hints.** Returning the existing value from `compute` leaves the map unchanged; returning `null` removes or keeps the key absent.
**Acceptance tests.** `PracticeTest#exercise1_limitAndReleaseSingleThreaded`, `#exercise1_neverOverspendsUnderContention`.
**Stretch.** Add a monthly limit checked in the same atomic step (hint: one value object (كائن قيمة: يُعرَّف بقيمته لا بهويته) holding both counters).

### Exercise 2 - Priority payment work queue (`p12_practice.Exercise2PaymentWorkQueue`)
**Scenario.** Urgent payments (before a cut-off) must be processed first, but within a priority level payments must stay in
arrival order, and the queue must push back when overloaded.
**Requirements.**
1. Order: URGENT, then NORMAL, then BULK; FIFO within a priority.
2. `submit` returns false when `maxPending` is reached.
3. Consumers poll with a timeout; 4 consumers process 5,000 payments exactly once.
**Hints.** `PriorityBlockingQueue` is not stable; add a sequence number from an `AtomicLong` as tie-breaker. It is also
unbounded, so the size check gives approximate back-pressure (a `Semaphore` makes it strict).
**Acceptance tests.** `PracticeTest#exercise2_priorityThenFifo`, `#exercise2_backPressureAndConcurrentConsumers`.
**Stretch.** Prevent starvation (تجويع: خيط لا يحصل على المورد أبداً) of BULK payments (age-based priority boost).
