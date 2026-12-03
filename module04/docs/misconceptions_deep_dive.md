# Module 04 deep dive - concurrent collections: internals, misconceptions and production pitfalls

Code: `module04.p11_misconceptions` (one class per misconception, each with a `Bad...` and a `Good...` version).
Proofs: `MisconceptionsTest`, where every BAD test forces the race deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) with a 2-party barrier placed at
the exact point between "check" and "act", so the interleaving that breaks production happens on every run.
New to these collections? Read the simple examples in `module04.p01_basics` first (see `module04.md`).

---

## Part A - What is really inside

### A.1 ConcurrentHashMap (Java 8+)

```mermaid
flowchart TD
    P["put(k, v)"] --> H["spread(hash(k)) then index = (n - 1) & h"]
    H --> E{"bin empty?"}
    E -->|yes| C["CAS the new node into the slot: no lock at all"]
    E -->|no| F{"head is a ForwardingNode?"}
    F -->|yes| HT["help the resize, then retry in the new table"]
    F -->|no| L["synchronized on the bin's FIRST node"]
    L --> T["walk the list or TreeBin, insert or replace"]
    T --> TR{"list length >= 8 and table >= 64?"}
    TR -->|yes| TB["treeify the bin into a red-black tree"]
    TR -->|no| D["addCount: baseCount CAS, or a CounterCell on contention"]
    TB --> D
    D --> R{"size > sizeCtl (0.75 n)?"}
    R -->|yes| RS["resize: threads transfer stripes of bins, leave ForwardingNodes"]
```

| Mechanism | What it means for you |
|---|---|
| Reads (`get`, `containsKey`) take **no lock**: volatile reads of the table slot and node fields | Reads scale with cores. A `get` that sees a value also sees everything the writer did before its `put` (happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر)). |
| Writes lock **one bin** (the first node), not the map; an empty bin is filled by a single CAS | Different keys usually do not block each other, but keys in the **same bin** do, including while a `compute*` function runs. |
| `size()` = `baseCount` + sum of `CounterCell`s (the `LongAdder` design) | Cheap, but only an **estimate** under concurrent writes; never a basis for a limit (misconception 3). |
| Resize is cooperative: writers that hit a `ForwardingNode` help move bins | Writes slow down during a resize; pre-size maps you know will be large: `new ConcurrentHashMap<>(expected)` (CHM's constructor already accounts for the load factor (معامل التحميل: نسبة الامتلاء قبل التوسيع)). |
| Iterators, `forEach`, `reduce*`, `search*` traverse live bins | **Weakly consistent**: no `ConcurrentModificationException`, but no snapshot (لقطة متسقة للحالة في لحظة واحدة) either (misconception 4). |
| No `null` keys or values | `get` returning `null` must unambiguously mean "absent", otherwise `get` + `containsKey` would be a race (misconception 5). |
| The function of `compute`, `computeIfAbsent`, `computeIfPresent`, `merge` runs **while holding the bin lock** | Keep it short, pure, non-blocking, and never touch the same map from inside it (misconception 2). |

Memory: each entry is a `Node` (hash, key, value, next): about 32 bytes plus key and value objects (كائن قيمة: يُعرَّف بقيمته لا بهويته). A map of 10
million `Long` balances keyed by `String` ids is well over 1 GB of heap (الكومة); boxing (تغليف القيم الأولية في كائنات وفكها) is part of that (module14).

### A.2 CopyOnWriteArrayList / CopyOnWriteArraySet

- A `volatile Object[]`. Readers read the reference and walk that array: no locking, and they see a frozen snapshot.
- Every write takes a lock, copies the entire array with one change (`Arrays.copyOf`), and publishes the new array.
- Cost of n single appends: about n squared / 2 element copies, plus n garbage arrays. Ideal for small, read-mostly
  data (listeners, rules, routing tables); terrible for logs, queues or anything written per request.
- `CopyOnWriteArraySet` is backed by the list: `add` is O(n) because it must check for duplicates.

### A.3 The queues

| Queue | Bounded? | Blocking? | Internals | Use for |
|---|---|---|---|---|
| `ArrayBlockingQueue` | always (fixed array) | yes | one `ReentrantLock`, two Conditions (`notEmpty`, `notFull`); optional fairness | a bounded hand-off with predictable memory |
| `LinkedBlockingQueue` | optional, **default `Integer.MAX_VALUE`** | yes | two locks (`putLock`, `takeLock`), so producers and consumers do not contend; a node per element | higher throughput (الإنتاجية: عدد العمليات في وحدة الزمن) hand-off, but **always pass a capacity** |
| `ConcurrentLinkedQueue` | no | no | lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) Michael-Scott CAS on head and tail; `size()` is O(n) | non-blocking FIFO where nobody waits |
| `LinkedTransferQueue` | no | yes | lock-free; `transfer` waits until a consumer receives the item | synchronous hand-off with buffering |
| `PriorityBlockingQueue` | no | `take` only | one lock around a binary heap; iteration is not in priority order | "most urgent first" work |
| `DelayQueue` | no | `take` only | a priority queue by deadline (موعد نهائي مطلق لإنهاء العملية) plus a leader thread waiting for the head | retries (إعادة المحاولة) and timeouts (مهلة زمنية قصوى) (`p09_delay`) |
| `SynchronousQueue` | capacity 0 | yes | direct hand-off, no storage | `Executors.newCachedThreadPool` (unbounded threads!) |

### A.4 ConcurrentSkipListMap / ConcurrentSkipListSet

A lock-free, sorted, probabilistic multi-level linked list: O(log n) `get`/`put`, sorted iteration and navigation
(`firstKey`, `headMap`, `ceilingEntry`). Iteration and views are weakly consistent; `size()` is O(n). Use it for
order books (دفتر الأوامر: أوامر البيع والشراء مرتبة بالسعر), time-indexed data and leaderboards that are written concurrently. More memory and slower point lookups
than CHM: do not use it just to have "a sorted CHM" if you only sort occasionally.

### A.5 Synchronized wrappers (`Collections.synchronizedMap/List`, `Hashtable`, `Vector`)

One lock for everything: every call serializes. Compound actions and **iteration** still need
`synchronized (theCollection) { ... }` held by the caller. They are correct but slow under contention (تنافس الخيوط على المورد نفسه), and easy to
misuse (`p01_basics.E09SynchronizedWrapper`).

---

## Part B - The 10 misconceptions

### Misconception 1 - "ConcurrentHashMap makes my code thread-safe"

**The misconception.** Replacing `HashMap` with `ConcurrentHashMap` fixes concurrency bugs.

**The production reality.** Each call is atomic; the *sequence* is not. `containsKey` then `put` lets two requests
with the same payment id both pass the check: the payment is accepted twice and the second write overwrites the
first. With a client retry storm after a timeout, the window is hit thousands of times an hour.

**The correct pattern.**
```java
// BAD                                              // GOOD: one atomic decision, the return value says who won
if (!payments.containsKey(p.id())) {                 boolean accepted = payments.putIfAbsent(p.id(), p) == null;
    payments.put(p.id(), p);                         // read-modify-write:
}                                                    balances.merge(id, amount, BigDecimal::add);
                                                     balances.computeIfPresent(id, (k, b) -> b.subtract(amount));
```
Across several JVMs the same rule moves to the database: a `UNIQUE` constraint on the idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) and
`INSERT ... ON CONFLICT DO NOTHING`, never "SELECT, then INSERT".

**Edge cases (حالة حدّية نادرة) and failure modes.** `get` + `replace(k, old, new)` is a valid CAS loop, but `replace` compares with
`equals`: for `BigDecimal`, `10.0` is not equal to `10.00`, so the loop can spin or fail forever if scales differ.

**Proof.** `M01CheckThenAct`; tests `M01.bad_bothThreadsPassTheCheck...`, `M01.good_exactlyOneWinner`.

### Misconception 2 - "computeIfAbsent is a free, lock-free cache loader"

**The misconception.** `cache.computeIfAbsent(key, this::loadFromProvider)` is the perfect memoizer (حفظ نتيجة الحساب لإعادة استخدامها), and the
function can do anything, including reading other cache entries.

**The production reality.** The function runs **while holding the bin lock**.
1. A slow loader (HTTP call to an FX provider) blocks every writer of that bin, **including different keys** that
   collide in it, and all callers of the same key. A 2-second provider timeout becomes a 2-second stall for unrelated
   currency pairs (زوج عملات مثل EUR/USD).
2. Calling back into the same map from the function (a cross rate built from its legs) throws
   `IllegalStateException: Recursive update` when the inner key shares the bin. Whether it shares depends on hash
   codes and table size, so it passes in dev (`EURGBP` from `EURUSD`, `USDGBP`) and fails in production. In
   `HashMap` the same pattern throws `ConcurrentModificationException`; in JDK 8 CHM it could loop forever.

**The correct pattern.** Resolve dependencies first, outside any lock, then publish:
```java
BigDecimal cached = cache.get(pair);
if (cached != null) return cached;
BigDecimal value = derived(pair) ? product(legsOf(pair).map(this::rate)) : source.apply(pair); // no lock held
BigDecimal raced = cache.putIfAbsent(pair, value);
return raced != null ? raced : value;
```
For expensive loads, memoize a `CompletableFuture` so the bin lock is held only to install the future
(`p07_cache.FxRateCache`). With Spring, use `@Cacheable(sync = true)` to avoid stampedes, and prefer Caffeine's
`AsyncLoadingCache` (Caffeine's synchronous `get(key, loader)` also blocks per key while loading).

**Edge cases and failure modes.** A loader that throws leaves no entry, so the next caller loads again (good), but a
loader that returns a *failed* future cached forever is a poisoned cache: remove failed futures. Never call
`computeIfAbsent` with a function that itself blocks on another thread that needs the same bin: that is a deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر).

**Proof.** `M02ComputeIfAbsentReentrancy`; `"Aa"` and `"BB"` have the same `hashCode`, so the test reproduces both
the `Recursive update` failure and the cross-key blocking every time.

### Misconception 3 - "size() is exact, so I can enforce a limit with it"

**The misconception.** `if (openOrders.size() < MAX) openOrders.put(id, order);`

**The production reality.** `size()` is an estimate while other threads write, and even an exact value would not
help: N threads all see `size < MAX` and all insert. "Max 5 open orders", "max 3 pending payouts (صرف مبلغ إلى المستفيد)", "max 100 sessions"
are exceeded exactly when the system is busiest.

**The correct pattern.** Reserve, then insert; give the reservation back on every exit path.
```java
int c;
do { c = reserved.get(); if (c >= limit) return false; } while (!reserved.compareAndSet(c, c + 1));
if (orders.putIfAbsent(id, order) != null) { reserved.decrementAndGet(); return false; }   // duplicate: release
```
A `Semaphore.tryAcquire()` is equivalent. Across instances: a conditional `UPDATE ... SET open = open + 1 WHERE
open < :max` (0 rows updated means rejected), or a Redis Lua script.

**Edge cases and failure modes.** A reservation leaked on an exception path permanently shrinks capacity: release in
`finally` or on the failure branch, and alert when "reserved" and "actual" drift apart.

**Proof.** `M03SizeAsLimit`; the BAD test ends with 2 open orders against a limit of 1.

### Misconception 4 - "Iterating a ConcurrentHashMap gives a consistent picture"

**The misconception.** Per-key atomic updates plus a loop over `values()` give a correct total.

**The production reality.** Iteration is weakly consistent and a transfer is two per-key updates. If the walk reads
account A, then a transfer moves 100 from A to B, then the walk reads B, the total includes 100 that never existed.
End-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) totals, exposure and reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) reports drift only under load, and never reproduce on a laptop.

**The correct pattern.** Make the invariant (ثابت يجب أن يبقى صحيحاً دائماً) one atomic unit:
- small, read-heavy state: an immutable (غير قابل للتغيير بعد الإنشاء) map in an `AtomicReference`; a transfer swaps in a new version, readers use
  one version (`GoodBalanceSheet`). The update function may run more than once, so it must be pure;
- large or write-heavy state: one lock over the group of keys, or a ledger (دفتر الأستاذ: السجل المحاسبي للقيود) with versioned snapshots (`p10_ledger`);
- in a database: run the report in one transaction at `REPEATABLE READ` / snapshot isolation (عزل اللقطة: كل معاملة ترى نسخة ثابتة من البيانات).

**Edge cases and failure modes.** `mappingCount()`, `reduceValues`, `search` and `forEach(parallelismThreshold, ...)`
have the same weak consistency. Copying `new HashMap<>(chm)` is **not** a snapshot either: it is just another walk.

**Proof.** `M04WeaklyConsistentIteration`; the BAD test reports 2,100 where the true total is always 2,000; a stress
test runs 4 writers and 4 readers and never sees a wrong total with the GOOD version.

### Misconception 5 - "ConcurrentHashMap is a drop-in replacement for HashMap"

**The misconception.** Same interface, same behaviour, just thread-safe (آمن عند الاستخدام من عدة خيوط معاً).

**The production reality.**
- `put(k, null)` throws `NullPointerException`. Code that used `null` as "known, no decision yet" breaks, typically
  on a rare path (a customer whose KYC (اعرف عميلك: التحقق من هوية العميل) check has not finished).
- Returning `null` from a `compute`/`merge`/`computeIfPresent` function **deletes** the entry. A "do not store zero
  balances" remapping makes a fully refunded account vanish, and the next deposit fails with "unknown account".
- Spring's `ConcurrentMapCache` hides the first problem by storing a `NullValue` sentinel when `allowNullValues` is
  true; turn that off and the same NPE appears.

**The correct pattern.** Model states explicitly (`enum KycStatus { PENDING, APPROVED, REJECTED }`); return `null`
from a remapping function only when deleting is the business outcome; use `computeIfPresent` and check the result to
get an atomic "exists and update".

**Proof.** `M05NullSemantics`; the same BAD class works on `HashMap` and throws on CHM.

### Misconception 6 - "CopyOnWriteArrayList is the thread-safe ArrayList"

**The misconception.** Any list shared between threads should be a COW list.

**The production reality.** Each write copies the array (100,000 appends copy about 5 billion references and create
100,000 arrays, which shows up as GC pauses, not as a slow method). Iterators are snapshots that never see newer
writes, and `iterator.remove()` throws `UnsupportedOperationException`. Check-then-act is still a race:
`if (!list.contains(c)) list.add(c)` subscribes a customer twice, so they get every notification twice.

**The correct pattern.** COW only for small, read-mostly data, with `addIfAbsent` for uniqueness. Write-heavy append
logs: `ConcurrentLinkedQueue` or a bounded `BlockingQueue`. Sets: `ConcurrentHashMap.newKeySet()`.

**Edge cases and failure modes.** A listener registered during a notification does not receive the current event; a
listener removed during a notification still receives it. Both are usually right, but document it.

**Proof.** `M06CopyOnWriteMisuse`.

### Misconception 7 - "The default queue absorbs bursts"

**The misconception.** Put a queue between the API and the workers and you are safe from spikes.

**The production reality.** `new LinkedBlockingQueue<>()`, `Executors.newFixedThreadPool(n)` and Spring's
`ThreadPoolTaskExecutor` (default `queueCapacity = Integer.MAX_VALUE`) are unbounded. When the downstream (الخدمة التالية التي نستدعيها) slows
down, the queue grows, latency (زمن الاستجابة) grows without limit (every item waits behind all the others), memory fills, and the
JVM dies with `OutOfMemoryError`, losing every queued payment at once. Ignoring the `false` from `offer()` on a
bounded queue silently drops work instead.

**The correct pattern.**
```java
BlockingQueue<String> q = new ArrayBlockingQueue<>(capacity);   // capacity = throughput x max queueing delay
if (!q.offer(payment, 50, TimeUnit.MILLISECONDS)) {
    rejected.increment();                                       // metric + alert
    return Admission.REJECTED_BUSY;                             // HTTP 429/503 with Retry-After
}
```
```java
// Spring
ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
ex.setCorePoolSize(16); ex.setMaxPoolSize(16);
ex.setQueueCapacity(500);                                       // never leave the default
ex.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy()); // or AbortPolicy -> 503
// or in application.yml: spring.task.execution.pool.queue-capacity: 500
```

**Edge cases and failure modes.** `ThreadPoolExecutor` only grows beyond `corePoolSize` when the queue is **full**:
with an unbounded queue, `maxPoolSize` is never used. `CallerRunsPolicy` slows the producer down, but if the
producer is the HTTP thread pool (مجموعة خيوط يُعاد استخدامها), it also stops accepting requests: choose it on purpose.

**Proof.** `M07UnboundedQueues`; the BAD intake accepts 100,000 payments with a stalled consumer and still reports
2 billion of free capacity.

### Misconception 8 - "take() means the item is handled"

**The misconception.** A worker that took a payment from the queue will process it.

**The production reality.** `take()` removes the item before any work. An exception, a dead worker thread or a
killed pod loses it: in-memory queues are at-most-once (مرة واحدة على الأكثر، وقد يضيع). The client already got `202 Accepted`; nothing records the
loss.

**The correct pattern.** Separate "delivered" from "done": move the item to an in-flight table with a deadline,
`ack` on success, `nack` (requeue) on failure, and a reaper that requeues items whose deadline expired, the same
model as SQS visibility timeouts and Kafka offsets. That is at-least-once (مرة واحدة على الأقل، وقد يتكرر), so the handler must be idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة)
(dedupe (إزالة التكرار) by payment id, module15 P05/P06). Across restarts, persist first: transactional outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل) (module15 P16) or a
durable broker. With Spring Kafka, commit offsets after processing (`AckMode.RECORD` or `MANUAL`), never before.

**Edge cases and failure modes.** A visibility timeout shorter than the slowest processing causes duplicate
processing while the first worker is still running: size it from p99 (المئين 99: زمن أبطأ 1٪ من الطلبات) processing time, or extend it (heartbeat).

**Proof.** `M08TakeIsNotProcessed`; the GOOD tests cover a failure (nack and retry) and a crash (requeued after the
visibility timeout, using an injected clock).

### Misconception 9 - "Objects in a concurrent map are thread-safe"

**The misconception.** `accounts.get(id).balance += amount` is safe because `accounts` is a CHM.

**The production reality.** The map only protects its own structure and publishes the reference safely at `put`
time. Mutating a value in place is an unsynchronized read-modify-write: deposits are lost, and without `volatile` or
a lock other threads may not see the new balance at all. The same bug appears with Spring `@Cacheable` methods that
return a mutable (قابل للتغيير بعد الإنشاء) object: every caller gets the **same cached instance**, and one caller's modification leaks into all
the others.

**The correct pattern.** Immutable values replaced atomically:
```java
record Account(String id, long balanceCents, long version) {
    Account deposit(long c) { return new Account(id, balanceCents + c, version + 1); }
}
accounts.computeIfPresent(id, (k, a) -> a.deposit(cents));
```
or thread-safe values (`AtomicLong`, `LongAdder`), or return defensive copies (نسخة دفاعية تمنع التعديل من الخارج) from caches.

**Proof.** `M09MutableValues`; with the barrier both deposits read 1,000 and one is lost.

### Misconception 10 - "LongAdder is the fastest counter, so I use it for limits"

**The misconception.** `if (spent.sum() + amount <= limit) spent.add(amount);`

**The production reality.** `sum()` adds cells without stopping writers (not a snapshot) and the check is separate
from the add. Two 600 payments against a 1,000 daily limit both see 0 and both pass: 1,200 spent. The overshoot grows
with the number of concurrent authorizations, exactly during peak traffic or a card-testing attack.

**The correct pattern.** A conditional atomic update:
```java
long cur;
do { cur = spent.get(); if (cur + amount > limit) return false; } while (!spent.compareAndSet(cur, cur + amount));
```
Across instances: `UPDATE card_limits SET spent = spent + :amt WHERE card_id = :id AND spent + :amt <= :limit`
(rows updated = 0 means declined). Keep `LongAdder` for metrics.

**Edge cases and failure modes.** A reversal (عكس القيد بقيد مقابل بدلاً من حذفه) or a downstream decline must release the amount; a CAS loop under
extreme contention on one hot card spins: a per-card single-writer (partitioned queue) removes the contention.

**Proof.** `M10AdderLimits`; a stress test with 5,000 concurrent authorizations stops at most 7 cents below the limit
and never above it.

---

## Part C - Failure modes that never show up locally

| Trap | Why local testing misses it | What to do |
|---|---|---|
| Races need two cores and the right timing | laptops and CI runners have few cores, tests are short | force interleavings with barriers/hooks (as here), run stress tests repeatedly, use jcstress for low-level code |
| Hash collisions (تصادم: مفتاحان في الخانة نفسها) decide whether `computeIfAbsent` re-entrancy fails | small dev data sets spread keys across bins | never re-enter the map from a mapping function |
| A CHM "cache" without eviction is a memory leak (تسرب الذاكرة: كائنات لا تُحرَّر) | dev runs have a few hundred keys | bound it (Caffeine with `maximumSize`/`expireAfterWrite`) or purge (`p06_idempotency`, `p08_ratelimiter`) |
| Unbounded queues only grow when the downstream is slow | local downstreams are fast mocks | bounded queues, load tests with an injected slow dependency |
| `Thread.sleep` in tests "fixes" races | it hides them | latches and barriers, never sleeps for synchronisation |
| Weakly consistent reports are only wrong under write load | reports run on a quiet system | snapshot reads, invariant checks (sum of all balances is constant) in production monitoring |
| Resize during traffic spikes slows writers | small maps never resize | pre-size maps with known cardinality |
| The common `ForkJoinPool` is shared (parallel streams, async without an executor) | nothing else runs locally | dedicated executors for blocking work |

---

## Part D - Choosing, and the mental model shift

```mermaid
flowchart TD
    Q["Shared data between threads"] --> K{"key -> value?"}
    K -->|yes| S{"needs sorting / ranges?"}
    S -->|no| CHM["ConcurrentHashMap + atomic ops"]
    S -->|yes| CSL["ConcurrentSkipListMap"]
    K -->|no| L{"list read far more than written, and small?"}
    L -->|yes| COW["CopyOnWriteArrayList"]
    L -->|no| W{"someone waits for items?"}
    W -->|yes| BQ["bounded ArrayBlockingQueue / LinkedBlockingQueue(capacity)"]
    W -->|no| CLQ["ConcurrentLinkedQueue"]
    CHM --> X{"invariant across several keys?"}
    X -->|yes| LOCK["lock / immutable snapshot / DB transaction"]
```

### Mental model shift

| Old belief | New belief |
|---|---|
| "Use a concurrent collection and it is thread-safe." | Each **call** is atomic. My **decision** must be one call (`putIfAbsent`, `compute`, `merge`, CAS). |
| "`computeIfAbsent` is a cache loader." | It is a lock. The function must be short, pure, non-blocking and must not touch the same map. |
| "`size()`, `sum()`, iteration tell me the state." | They are estimates of a moving target. Limits need reservations; reports need snapshots. |
| "Per-key atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) keeps my books balanced." | Invariants across keys need one atomic unit: a lock, an immutable version or a DB transaction. |
| "CHM equals HashMap with locks." | No nulls; `null` from a remapping function deletes. |
| "COW is the thread-safe list." | COW is for small read-mostly data. Logs and queues use queues. |
| "Queues absorb bursts." | Unbounded queues turn overload into OOM. Bound every queue and make "full" an explicit signal. |
| "Taken means handled." | Taken means delivered. Done is an ack; plan for redelivery and idempotency. |
| "The map is concurrent, so the values are." | Values must be immutable or thread-safe themselves; never mutate a shared value in place. |
| "One JVM is the system." | Every in-memory guarantee ends at the process boundary; the DB constraint, conditional update or broker is the real source of truth. |

### Checklist before shipping code that uses a concurrent collection

- [ ] Every check-then-act is one atomic call, or guarded by a lock that covers both steps.
- [ ] No `compute*`/`merge` function blocks, does I/O, or touches the same map.
- [ ] No limit is enforced with `size()`, `sum()` or iteration.
- [ ] Multi-key invariants (totals, transfers) use a lock, an immutable snapshot or a transaction.
- [ ] No `null` values; no remapping function returns `null` by accident.
- [ ] COW collections are small and read-mostly.
- [ ] Every queue and executor queue is bounded; `offer` results are handled; rejections are visible.
- [ ] Work taken from a queue is acked after processing; handlers are idempotent.
- [ ] Values stored in shared maps or caches are immutable (or copied on the way out).
- [ ] The same rule is enforced again at the durable layer (unique constraint (قيد تفرّد يمنع تكرار القيمة في قاعدة البيانات), conditional update) for multi-instance deployments.
