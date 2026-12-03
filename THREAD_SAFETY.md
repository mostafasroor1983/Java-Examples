# Thread safety, simply

A class is **thread-safe** when many threads can use it at the same time and it still behaves correctly:
no lost updates, no broken rules (like "balance never below zero"), no crashes, no threads stuck forever.

Each class below has a short **"Thread safety"** note at the top of its code, and a `*ThreadSafetyTest` next to its
other tests that proves the note. Read the note, then the test.

## The 6 ways to make code thread-safe

| # | Way | In one sentence | Example class |
|---|---|---|---|
| 1 | **One atomic call** | Let a concurrent collection do check-and-change in one call (`merge`, `compute`, `putIfAbsent`). | `BalanceStore`, `IdempotencyCache` |
| 2 | **A lock** | Only one thread at a time runs the code inside `synchronized` or `lock()`/`unlock()`. | `Account`, `P08LruCache` |
| 3 | **Compare-and-set (CAS)** | "Save only if nobody changed it since I read it", otherwise try again. No lock needed. | `CasCounter`, `CreditLimitReserver` |
| 4 | **Immutable snapshots** | Never change data in place; build a new read-only copy and swap it in. | `QuoteBook`, `FraudRuleRegistry` |
| 5 | **volatile** | Makes a change visible to other threads. It does NOT make `x++` safe. | `VolatileFlag` |
| 6 | **Don't share** | Data used by only one thread needs no protection (local variables, thread confinement). | `VolatileFlag.iterations` |

## The classes

| Class | Thread-safe? | Why, in a few words | Test |
|---|---|---|---|
| module04 `IdempotencyCache` | YES | check and save in one `compute` | `IdempotencyCacheThreadSafetyTest` |
| module04 `BalanceStore` | YES | every update is one map call | `BalanceStoreThreadSafetyTest` |
| module04 `BrokenBalanceStore` | **NO** | get, then put: credits get lost | `BalanceStoreThreadSafetyTest` |
| module04 `FraudRuleRegistry` | YES | copy-on-write list | `FraudRuleRegistryThreadSafetyTest` |
| module04 `SlidingWindowRateLimiter` | MOSTLY | lock per key; small gap in purge | `SlidingWindowRateLimiterThreadSafetyTest` |
| module04 `InMemoryDoubleEntryLedger` | YES | lock per account, fixed lock order | `InMemoryDoubleEntryLedgerThreadSafetyTest` |
| module04 `FxRateCache` | YES | one loader, others wait for its result | `FxRateCacheThreadSafetyTest` |
| module09 `Counters` | 2 NO, 3 YES | `++` is three steps | `CountersThreadSafetyTest` |
| module09 `Account` | YES | `synchronized`, fixed lock order | `AccountThreadSafetyTest` |
| module09 `VolatileFlag` | YES (one runner) | volatile stop flag | `VolatileFlagThreadSafetyTest` |
| module09 `WaitNotifyQueue` | YES | `synchronized` + wait in a loop | `WaitNotifyQueueThreadSafetyTest` |
| module10 `CasCounter` | YES | compare-and-set loop | `CasCounterThreadSafetyTest` |
| module10 `QuoteBook` | YES | immutable snapshot swapped atomically | `QuoteBookThreadSafetyTest` |
| module10 `TornQuote` | **NO** | two fields written in two steps | `QuoteBookThreadSafetyTest` |
| module10 `CreditLimitReserver` | YES | compare-and-set loop | `CreditLimitReserverThreadSafetyTest` |
| module11 `ReentrantLockAccount` | YES | lock + Condition | `ReentrantLockAccountThreadSafetyTest` |
| module11 `ReadWriteFxCache` | YES | read-write lock | `ReadWriteFxCacheThreadSafetyTest` |
| module15 `P08LruCache` | YES | one lock; even `get` writes | `P08LruCacheThreadSafetyTest` |
| module15 `P07TokenBucketRateLimiter` | YES | one lock; two fields change together | `P07TokenBucketRateLimiterThreadSafetyTest` |

## How the tests prove it

- **Many threads at once:** `runTogether(n, task)` starts all threads at the same moment, then the test checks the
  rule that must hold (for example "exactly 100 of 200 withdrawals succeed" or "the total never changes").
- **Step by step:** the test pauses one thread inside the class with a latch, checks that a second thread is
  waiting (`awaitParked`), then lets the first one go. This shows *who waits for whom*, every run.
- **Broken classes:** a race depends on timing, so the test retries a few rounds until the bug shows up.

## Five questions to ask about any class

1. Which fields change after construction? (Fields that never change, `final` and immutable, are always safe.)
2. Is there a check followed by an action ("if enough money, subtract")? Both must happen in ONE step.
3. Do two fields have to change together? Protect them with the same lock, or put them in one object.
4. If there are several locks, are they always taken in the same order? (If not: deadlock.)
5. Does it only need to be safe inside one server? (Several servers need the database or a shared store.)
