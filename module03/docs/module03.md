# Module 03 - Collections and HashMap Internals

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `module03`. Domain: transaction lists, settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) queues, fee tiers, FX pairs, account caches, ledgers (دفتر الأستاذ: السجل المحاسبي للقيود).

## Overview
Choosing the right collection decides whether an end-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) job finishes in seconds or hours. This module explains
how `HashMap` actually works (hash spreading, buckets (خانة في جدول التجزئة), treeification (تحويل سلسلة الدلو إلى شجرة), resize), when `TreeMap`, `LinkedHashMap`,
`ArrayDeque` and `PriorityQueue` win, and then applies them to two core banking tasks:
**statement reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك)** (`p08_reconciliation.StatementReconciler`) and **point-in-time balances with back-valued postings (قيد مُرحَّل بتاريخ قيمة سابق، يعيد احتساب كل الأرصدة بعده)**
(`p07_history.BalanceHistory`). All collections here are single-threaded. Module04 covers concurrent ones.

## Learning objectives
- Explain `HashMap` lookup, collision (تصادم: مفتاحان في الخانة نفسها) handling, treeification and resizing, and pre-size maps correctly.
- Pick a collection by access pattern (index, key, order, range, priority) and justify it with Big-O.
- Turn an O(n x m) matching problem into O(n + m) with a hash index.
- Use `NavigableMap` (`floorEntry`, `tailMap`, `subMap`) for time-based financial queries.

## Prerequisites
- Module02 (`equals`/`hashCode` contract (عقد: ما تضمنه الدالة للمستدعي)): every hash-based structure here depends on it.

## Java version notes
| Feature | Status | Where |
|---|---|---|
| Records, `Stream.toList()` | **Java 17** (`toList` since 16) | `p08_reconciliation`, tests |
| Collections APIs used | Java 8+ | everywhere; module compiled with `--release 17` |
| Sequenced collections (`getFirst`, `reversed`) | **Java 21** only, not used here | mention only: would simplify `LinkedHashMap` LRU code |

## Choosing a collection (the 10-second answer)
| Need | Use | Why |
|---|---|---|
| Indexed list, iteration | `ArrayList` | contiguous memory, O(1) get, cache friendly |
| Stack / queue / deque | `ArrayDeque` | faster than `LinkedList`, never use `Stack` |
| Ordering by priority | `PriorityQueue` | binary heap (الكومة), O(log n) offer/poll |
| Key lookup | `HashMap` | O(1) average |
| Sorted keys, range queries | `TreeMap` | red-black tree (شجرة حمراء-سوداء متوازنة), O(log n), `floorEntry`, `subMap` |
| Insertion/access order | `LinkedHashMap` | LRU in 10 lines |
| Set semantics | `HashSet` / `TreeSet` | wrappers around the maps |

### Two everyday use cases per collection (`module03.p05_usecases`)
Each class is small and handles one real scenario per use case; `CollectionUseCasesTest` has one `@Nested` group per
collection with a test for each use case.

| Collection | Use case 1 | Use case 2 | Key method(s) |
|---|---|---|---|
| `ArrayList` (`ArrayListUseCases`) | page through a statement (page 0, 1, 2 ...) | total of settled transactions, declined ones removed | `subList`, `removeIf` |
| `ArrayDeque` (`ArrayDequeUseCases`) | FIFO: process payment requests in arrival order, a failure goes to the back once | LIFO: undo the last cart action first | `pollFirst`/`offerLast`, `push`/`poll` |
| `PriorityQueue` (`PriorityQueueUseCases`) | process urgent payments first, then oldest first | top-K largest transactions with a min-heap of size K | `Comparator...thenComparing`, `poll` |
| `HashMap` (`HashMapUseCases`) | find an account by id in O(1) | total spend per merchant (التاجر) | `putIfAbsent`, `merge` |
| `TreeMap` (`TreeMapUseCases`) | fee tier for an amount (bracket lookup) | total of daily amounts between two dates | `floorEntry`, `subMap` |
| `LinkedHashMap` (`LinkedHashMapUseCases`) | LRU cache of FX rates (سعر صرف العملة) | basket quantities in first-added order | access order + `removeEldestEntry`, `merge` |
| `HashSet` (`HashSetUseCases`) | process each event once (ignore redeliveries) | block transfers to blocked countries | `add` returns false, `contains` |
| `TreeSet` (`TreeSetUseCases`) | distinct currencies in sorted order | next settlement date on or after a day | natural ordering, `ceiling` |

Traps shown in the code: iterating a `PriorityQueue` is **not** in priority order (only `poll` is); `subList` is a
view of the original list (copy it before returning); `pop` throws on an empty deque while `poll` returns `null`;
`floorEntry` returns `null` below the first key.

### Two advanced use cases per collection (same classes, use cases 3 and 4)
These are the classic interview patterns; each one beats the naive approach by a complexity class.

| Collection | Use case 3 (advanced) | Use case 4 (advanced) | Why it is fast / the trick |
|---|---|---|---|
| `ArrayList` | first transaction at/after a time: `Collections.binarySearch` + insertion point | merge two time-sorted feeds with two indexes into a pre-sized list | O(log n) lookup (step back over duplicate keys); O(n + m) merge instead of re-sorting |
| `ArrayDeque` | highest price in every window of K ticks (**monotonic deque (طابور ثنائي رتيب)** of indexes) | AML (مكافحة غسل الأموال) fund tracing: accounts reachable within N hops (**BFS** frontier) | each index enters/leaves once, O(n) not O(nK); the visited map stops cycles |
| `PriorityQueue` | **K-way merge (دمج K قوائم مرتبة)** of K sorted regional feeds | **running median** of payment amounts with two heaps | heap holds one head per feed, O(N log K); max-heap lower half + min-heap upper half, O(log n) per add |
| `HashMap` | two invoices (فاتورة) that exactly match a payment (**complement lookup**, "two-sum") | group postings (ترحيل: قيد يُسجَّل على حساب في الدفتر) by (account, currency) with a **record key** + `computeIfAbsent` | O(n) instead of O(n^2) pairs; records give correct equals/hashCode for composite keys |
| `TreeMap` | **order book (دفتر الأوامر: أوامر البيع والشراء مرتبة بالسعر)**: best bid/ask, market buy walks the cheapest asks | **interval overlap**: reject a maintenance window that overlaps a booked one | reversed comparator for bids, `pollFirstEntry`; only the two neighbours (`floorEntry`/`ceilingEntry`) can overlap |
| `LinkedHashMap` | idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) that **expire by time**, purged from the head | **first non-repeating** reference in a settlement file | insertion order = time order, so stop at the first live key; count pass + walk in first-seen order |
| `HashSet` | **reconciliation** via set algebra: matched / missing at bank / missing in ledger | **longest streak** of consecutive active days | `retainAll`/`removeAll` on copies, O(n + m); only count from a day whose previous day is absent, O(n) |
| `TreeSet` | **near-duplicate** card payments within a time window (out-of-order (وصول الأحداث بغير ترتيبها الأصلي) arrival) | live merchant **leaderboard** with a custom comparator | `lower`/`higher` check the nearest times only (exact same instant handled separately); the comparator must break ties and an element must be removed before its key changes |

## HashMap internals (`module03.p02_hashmapinternals`)
1. `h = key.hashCode()`
2. spread: `h ^ (h >>> 16)` so high bits influence the index
3. `index = (n - 1) & h` with `n` a power of two
4. bucket is a linked list; **treeified** to a red-black tree when the bucket reaches 8 nodes and the table has at least 64 slots (`TREEIFY_THRESHOLD`, `MIN_TREEIFY_CAPACITY`); untreeified below 6
5. resize at `size > capacity * 0.75`; the table doubles and each bucket splits in two (lo/hi lists) without rehashing

`ColliderKey` has a constant `hashCode`; the test inserts 100 of them to force treeify and shows lookups still work.
Because it implements `Comparable`, tree lookups are O(log n); without it the tree degrades to tie-break by identity.

`HashMapInternals.capacityFor(expected)` shows why `new HashMap<>(expected)` is **wrong** when you want no resize:
you need `expected / 0.75` rounded up to a power of two.

## BAD vs GOOD
```java
// BAD: ConcurrentModificationException
for (String tx : txs) if (tx.endsWith("-declined")) txs.remove(tx);
// GOOD
txs.removeIf(tx -> tx.endsWith("-declined"));
```
```java
// BAD: three map operations, racy on a concurrent map
Integer c = counts.get(k); counts.put(k, c == null ? 1 : c + 1);
// GOOD
counts.merge(k, 1, Integer::sum);
```

## Exercises
1. **FxPairMap** - composite record key `Pair(base, quote)`; direct, inverse (`1/r`) and cross-rate via USD.
2. **EventFrequencyAnalyzer** - three versions of counting (`get/put`, `getOrDefault`, `merge`), deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) top-N, `TreeMap` and `LinkedHashMap` views.
3. **AccountCache v1/v2/v3** - unbounded `HashMap`; `LinkedHashMap(accessOrder=true)` + `removeEldestEntry`; hand-rolled `HashMap` + doubly linked list with O(1) operations.

`module03.p06_ledgers.TransactionLedger` combines all three structures and exposes a reconciliation invariant (ثابت يجب أن يبقى صحيحاً دائماً).

## Key Takeaways
- Default to `ArrayList` and `ArrayDeque`; `LinkedList` almost never wins.
- `HashMap` iteration order is unspecified and changes after resize: never depend on it.
- `TreeMap.floorEntry` is the idiomatic tool for tiered pricing and "balance as of".
- `LinkedHashMap` in access-order mode is a complete LRU cache.
- Pre-size maps using `expected / loadFactor`, not `expected`.
- Bad `hashCode` turns O(1) into O(n) (or O(log n) after treeify, if `Comparable`).

## Cheat Sheet
| Operation | ArrayList | LinkedList | ArrayDeque | HashMap | TreeMap |
|---|---|---|---|---|---|
| get(i) | O(1) | O(n) | - | - | - |
| add at end | O(1)* | O(1) | O(1)* | - | - |
| add at head | O(n) | O(1) | O(1)* | - | - |
| contains/get key | O(n) | O(n) | O(n) | O(1)* | O(log n) |
| range query | - | - | - | - | O(log n + k) |
`*` amortised (متوسط التكلفة على المدى الطويل) / average.

## 10 Interview Q&A
1. **How does HashMap handle collisions?** Linked list per bucket, becomes a red-black tree at 8 nodes when the table has 64+ slots.
2. **Why is the table size a power of two?** `(n-1) & hash` replaces modulo; resize can split buckets with one bit test.
3. **What does the load factor (معامل التحميل: نسبة الامتلاء قبل التوسيع) control?** Memory vs collision trade-off (مفاضلة بين مزايا وعيوب); 0.75 is the default balance.
4. **Is HashMap ordered?** No. `LinkedHashMap` keeps insertion/access order, `TreeMap` keeps sorted order.
5. **What is the complexity of `TreeMap.get`?** O(log n) with comparisons; keys must be `Comparable` or you supply a `Comparator`.
6. **How would you implement an LRU cache?** `LinkedHashMap(cap, 0.75f, true)` + `removeEldestEntry`, or HashMap + doubly linked list for full control.
7. **Why is `ArrayList.remove(int)` O(n)?** It shifts the tail left with `System.arraycopy`.
8. **What is fail-fast (فشل سريع: الإبلاغ عن الخطأ فوراً) iteration?** `modCount` check throws `ConcurrentModificationException` on structural change during iteration; it is best effort, not a guarantee.
9. **`PriorityQueue` iteration order?** Heap order, not sorted. Only `poll()` gives sorted output.
10. **When would you pick `LinkedList`?** Almost never; `ArrayDeque` for deque ops, `ArrayList` otherwise. Possibly when you hold a `ListIterator` and remove in the middle repeatedly.

## Exercises for the reader
1. Add a `TreeMap`-based `between(Instant, Instant)` to `AccountCacheV3` tracking last access time (LRU with TTL (مدة الصلاحية قبل الحذف التلقائي)).
2. Measure `ArrayList` vs `LinkedList` for 1M `add(0, x)` calls and explain the result.
3. Write a `MultiCurrencyLedger` keyed by `(accountId, currency)` record and reconcile per currency.

---

## Production deep dive

### Example 1: `p08_reconciliation.StatementReconciler`
Every bank reconciles its internal ledger against external statements (correspondent banks (البنك المراسل الذي يمرر التحويلات الدولية), card schemes (شبكة البطاقات مثل Visa وMastercard), payment rails (شبكة الدفع مثل البطاقات أو التحويلات))
at least daily. Unexplained differences ("breaks") must be investigated, so regulators (الجهة الرقابية) expect reconciliation evidence.

```mermaid
flowchart LR
    S[Statement lines] -->|index by reference, O n| IDX[(HashMap ref -> line)]
    L[Ledger lines] -->|walk once, O m| CMP{match?}
    IDX --> CMP
    CMP -->|same ccy and amount| M[MATCHED]
    CMP -->|differs| AM[AMOUNT_MISMATCH]
    CMP -->|absent| MS[MISSING_IN_STATEMENT]
    IDX -->|left over| UX[UNEXPECTED_IN_STATEMENT]
    S -->|repeat ref| D[DUPLICATE]
```
**Expected behaviour.** Amounts are compared with `compareTo` (so `10.0` equals `10.00`), and the currency must match too.
Duplicates on either side are reported rather than silently overwritten, because a duplicate usually means a re-sent file or a
double booking. Output order follows the ledger (`LinkedHashMap`) so reports are diffable; the summary is an `EnumMap`.

**Edge cases (حالة حدّية نادرة) and failure scenarios.**
- *Timing breaks:* a payment booked at 23:59 may appear on tomorrow's statement. Real engines carry unmatched items
  forward for N days before escalating. This class reports a single day only.
- *Many-to-one matches:* one statement line (كشف الحساب) can settle several ledger lines (netting (المقاصّة: حساب صافي المبالغ بين الأطراف)). That needs grouping by settlement
  reference first (see module06 `SettlementReport`).
- *Memory:* 200k lines is trivial. Hundreds of millions need streaming from sorted files or a database join instead.

**Trade-offs.** A hash join is O(n + m) with O(n) memory. A sort-merge join is O(n log n) with streaming memory, which is
better when both sides arrive sorted from the database.

### Example 2: `p07_history.BalanceHistory`
**Why it matters.** Interest accrual (استحقاق الفائدة تدريجياً), minimum-balance fee waivers (إعفاء من الرسوم عند تحقق شرط مثل حد أدنى للرصيد) and statements need the balance *as of a value date (تاريخ القيمة: متى يُحتسب أثر القيد)*,
not "now". Corrections are often **back-valued (قيد بتاريخ قيمة سابق يغيّر الأرصدة اللاحقة)**: booked today with last week's value date.

| Operation | `TreeMap` method | Cost |
|---|---|---|
| Balance on any date (including quiet days (أيام بلا حركة على الحساب، يُرحَّل فيها رصيد اليوم السابق)) | `floorEntry(date)` | O(log n) |
| Apply a back-valued posting | `tailMap(valueDate, true)` | O(log n + k) |
| Minimum balance over a period | `subMap(from, true, to, true)` | O(log n + k) |

**Edge cases.** Dates before the first posting return zero. A minimum over a period includes the balance carried *into* the
period, even when the period contains no postings (a classic off-by-one bug in fee-waiver code).

## In-memory vs production
Both classes are **read models (نموذج قراءة مشتق من البيانات الأصلية)**: the source of truth is the ledger table. In production, reconciliation reads from
immutable (غير قابل للتغيير بعد الإنشاء), timestamped snapshots (لقطة متسقة للحالة في لحظة واحدة) so it can be re-run for audit (التدقيق), and `BalanceHistory` is rebuilt from ledger entries or kept as a
materialised `daily_balance` table updated in the *same* transaction as the posting.

## Misconceptions (BAD/GOOD, tested)

The intuitive version of each idea below is wrong in a way that compiles and often passes simple tests. Each row has a BAD/GOOD pair in `module03.p13_misconceptions` and a test that shows the BAD version failing. Full explanations, simple examples, fixes and a module takeaway: [misconceptions.md](misconceptions.md).

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | I can remove inside a for-each loop | `ConcurrentModificationException`, or skipped elements with an index loop | `removeIf` / `Iterator.remove` |
| 2 | `List.of`/`Arrays.asList` are normal lists | `add` throws; `asList` writes through to the array | Copy before modifying |
| 3 | `list.remove(x)` removes the value x | On `List<Integer>` it removes by index | `remove(Integer.valueOf(x))` |
| 4 | `HashMap` keeps insertion order | Order follows hashes and can change | `LinkedHashMap` / `TreeMap` |
| 5 | `TreeSet` uses `equals` for duplicates | Same-amount payments are dropped | Comparator with a unique tie-breaker |
| 6 | Iterating a `PriorityQueue` is sorted | Only the head is ordered | `poll()` in a loop |

## Common pitfalls
- Nested-loop matching (O(n x m)): fine in tests, a 6-hour batch in production.
- `BigDecimal.equals` for amount matching flags `10.0` vs `10.00` as a break.
- Overwriting duplicates in a `HashMap` (`put`) hides double bookings. Use `putIfAbsent` and report.
- Iterating a `HashMap` to produce a report gives unstable ordering. Use `LinkedHashMap` or `TreeMap`.
- Storing one row per calendar day per account, which multiplies storage by about 365 for dormant accounts.
- Mutating a key's `hashCode` fields while it is in a map (see module02).

## Production checklist
- [ ] Maps pre-sized for known volumes; keys are immutable value objects (كائن قيمة: يُعرَّف بقيمته لا بهويته).
- [ ] Matching compares amounts with `compareTo` and checks currency.
- [ ] Duplicates and unmatched items on both sides are reported, never dropped.
- [ ] Report ordering is deterministic (ترتيب التقرير حتمي: تظهر النتائج بالترتيب نفسه في كل تشغيل).
- [ ] Time-based queries use value date (not booking date (تاريخ التسجيل في الدفاتر، وقد يختلف عن تاريخ القيمة)) where the business rule demands it.

---

## Practice exercises
How to practise: copy the acceptance test, delete the reference solution, implement until green, then compare with
`module03.p12_practice`.

### Exercise 1 - Tiered FX fee schedule (`p12_practice.Exercise1TieredFeeSchedule`)
**Scenario.** FX fees depend on the amount band (1.0% below 1,000; 0.5% up to 10,000; 0.25% above) with a minimum fee. The app
also tells customers "send X more to reach a cheaper tier".
**Requirements.**
1. Lookup via `TreeMap.floorEntry` (lower bound inclusive).
2. The schedule must start at 0, and duplicate thresholds (حد يُطلق إجراءً عند تجاوزه) (including `1000` vs `1000.00`) are rejected.
3. Fee = amount x percent, rounded HALF_EVEN (تقريب المصرفيين: التعادل يذهب للرقم الزوجي) to cents, never below the minimum fee.
4. `nextThreshold(amount)` via `higherKey`.
**Hints.** A `TreeMap` compares with `compareTo`, so `put` returning non-null detects scale-different duplicates.
**Acceptance tests.** `PracticeTest#exercise1_tierBoundariesAndMinimumFee`, `#exercise1_invalidSchedules`.
**Stretch.** Support different schedules per currency pair (زوج عملات مثل EUR/USD) with an `EnumMap`/`Map<Pair, NavigableMap>`.

### Exercise 2 - Top-K merchants by spend (`p12_practice.Exercise2TopMerchants`)
**Scenario.** The monthly insights screen shows a customer's top merchants. Some customers have tens of thousands of
transactions, so sorting everything is wasteful.
**Requirements.**
1. Aggregate per merchant with `Map.merge`.
2. Keep a **min-heap of size K** (`PriorityQueue`), giving O(n log k).
3. Output sorted by spend descending, ties by merchant name ascending (deterministic).
4. `k <= 0` is rejected.
**Hints.** `PriorityQueue` iteration order is not sorted; sort the final K. The heap's comparator is the *reverse* of the output order.
**Acceptance tests.** `PracticeTest#exercise2_topKWithDeterministicTies`, `#exercise2_matchesFullSortOnRandomData`.
**Stretch.** Make it streaming: update the top-K incrementally as transactions arrive.
