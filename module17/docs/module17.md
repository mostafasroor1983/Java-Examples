# Module 17 - Revolut "Build It" (study guide)

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `com.revolut.buildit`. See `docs/README.md` for the index and one `approach_NN_*.md` per system.

## Overview
"Build It" rounds ask you to design and implement a small system end to end: requirements, model, concurrency, tests and
trade-offs (مفاضلة بين مزايا وعيوب), in about 45-60 minutes. Eight reference systems cover the usual prompts: load balancer (موازنة الحمل بين عدة خوادم), shopping cart, money transfer,
subscription billing (الفوترة), currency exchange, URL shortener, tiered rate limiter (تحديد المعدل: حد لعدد الطلبات في فترة) and a double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه) ledger (دفتر الأستاذ: السجل المحاسبي للقيود) (now with **immutable (غير قابل للتغيير بعد الإنشاء) reversals (عكس القيد بقيد مقابل بدلاً من حذفه)**).
Each `approach_NN_*.md` has the design and a "Deeper dive" with edge cases (حالة حدّية نادرة), failure scenarios and production notes.

## Learning objectives
- Turn requirements into explicit invariants (ثابت يجب أن يبقى صحيحاً دائماً) and choose the minimal concurrency mechanism that protects them.
- Reuse a small set of patterns: immutable values, a single mutable (قابل للتغيير بعد الإنشاء) aggregate, versioned snapshots (لقطة متسقة للحالة في لحظة واحدة), idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) claims, typed outcomes.
- State rounding, time and idempotency policies explicitly, and test them with exact numbers.
- Explain which guarantees are in-memory only and what production needs instead.

## Prerequisites
- Modules 01-04, 09-12 and 16. Module15 for problem-solving rhythm.

## Java version notes
Compiled with `--release 17`; tests use JUnit 5.10 and AssertJ 3.24. Records, sealed-free enums for outcomes, switch expressions and
`Stream.toList()` are used. No Java 20/21 features are required.

## The shape of every solution
1. Requirements -> invariants (money conserved, no overdraft (سحب على المكشوف: رصيد سالب مسموح), idempotent id, balanced entry).
2. Immutable records for values; one mutable aggregate with a clear lock or atomic swap.
3. Typed outcomes (`enum`) for business results; exceptions for invalid input/config.
4. Injected clock (`Supplier<Instant>`, `Supplier<LocalDate>`, `LongSupplier`).
5. Tests: happy path, every outcome, concurrency with exact totals.

## BAD vs GOOD across the eight
```java
// BAD: random short codes with retry-on-collision        GOOD: base62(sequence) - collision-free by construction
// BAD: rate table mutated in place (torn reads)          GOOD: immutable RateSnapshot in AtomicReference, versioned quotes
// BAD: balances as the source of truth                   GOOD: append-only journal, balances as a reconcilable projection
// BAD: discounts hard-coded in totals()                  GOOD: Discount functions over an immutable Snapshot
// BAD: daily limit read then written (race)              GOOD: checked and updated under the account lock
```

## Key Takeaways
- Idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) appear in 4 of 8 systems; make `putIfAbsent`/unique-constraint claiming a reflex.
- Versioned immutable snapshots solve "atomic config/rate update" without locks.
- A ledger's invariant is per-currency zero sum per entry; everything else is projection.
- Sliding window (نافذة منزلقة تتحرك مع الزمن) counter is the pragmatic middle between fixed windows and exact logs.
- Proration (احتساب نسبي حسب المدة المستخدمة) and rounding need a stated policy (HALF_EVEN (تقريب المصرفيين: التعادل يذهب للرقم الزوجي) for fairness, DOWN when the house must not lose).

## Cheat Sheet
| System | Core structure | Concurrency tool | Test that matters |
|---|---|---|---|
| Load balancer | COW list + health map | atomic counter | even split under 8 threads |
| Cart | LinkedHashMap lines | synchronized cart | exact pennies with stacked discounts |
| Transfer | per-account lock, id order | putIfAbsent idempotency | opposing transfers conserve total |
| Subscription | records + compute() | CHM compute | proration pennies, cancellation (الإلغاء) at period end |
| FX | AtomicReference snapshot | per-wallet monitor | stale quote rejected, pockets never overdrawn |
| Shortener | two CHMs + sequence | putIfAbsent race fix | one code for 16 concurrent shortens |
| Rate limiter | sliding counter windows | per-client monitor + global | weighted window, global ceiling exact |
| Ledger | journal + projection | RW lock + id set | reconcile() empty after 4000 concurrent entries |

## 10 Interview Q&A
1. **Why base62 of a sequence rather than a hash?** No collisions (تصادم: مفتاحان في الخانة نفسها), short codes, O(1); hashes need collision handling and are longer.
2. **How do you make rate updates atomic for readers?** Build a new immutable snapshot and swap the reference; quotes carry the version.
3. **Why round FX results down?** The institution must not lose fractions of a cent to rounding; state the policy explicitly.
4. **Why is the journal append-only (إلحاق فقط: لا تعديل ولا حذف)?** Auditability and rebuildability; corrections are new reversing entries.
5. **What does `reconcile()` protect against?** Bugs in the projection path; in production it compares DB balances to journal sums nightly.
6. **Fixed vs sliding counter vs token bucket (دلو الرموز: رصيد يُعاد ملؤه بمعدل ثابت) for an API?** Counter gives smooth limits with O(1) memory; bucket (خانة في جدول التجزئة) allows bursts; fixed is cheap but gamed at boundaries.
7. **How do you prorate a plan change?** Price difference times remaining days over period days; credit when negative; apply at the next invoice (فاتورة) or immediately.
8. **How does the cart keep totals non-negative?** Cap total discount at subtotal + shipping before subtracting.
9. **How would you scale the transfer system?** Partition by account id; same-shard transfers lock locally; cross-shard via saga (سلسلة معاملات محلية مع خطوات تعويض عند الفشل) with reserve/confirm.
10. **How do you test these without flakiness?** Inject clocks, start threads with a latch, await with a timeout (مهلة زمنية قصوى), assert exact totals.

## Exercises for the reader
1. Add weighted round robin (الدور الدائري: كل خادم بدوره) to the load balancer and prove the ratio under 8 threads (reference: `p09_practice.Exercise1WeightedRoundRobin`).
2. ~~Give the ledger a `reverse(entryId)`~~ now implemented as `Ledger.reverse(reversalId, originalId, reason)` (try it yourself first, then compare). Next step: support *partial* reversals and prove that the reversed total can never exceed the original.
3. Add quote expiry by time to `CurrencyExchange` in addition to version and test both rejections (a server-side variant is `p09_practice.Exercise2QuoteBook`).

---

## Production deep dive

### New: ledger reversals (`p01_ledger.Ledger#reverse`)
```mermaid
sequenceDiagram
    participant Ops as Ops user
    participant L as Ledger
    Ops->>L: reverse(r1, t1, "sent to wrong customer")
    L->>L: lookup t1 (read lock)
    L->>L: reversedOriginals.add(t1) (atomic claim)
    L->>L: post(r1, negated postings) (write lock, idempotent id)
    L-->>Ops: true
    Ops->>L: reverse(r2, t1, ...)
    L-->>Ops: false (already reversed)
```
Why: in a regulated ledger, posted entries are immutable. Corrections are visible, attributable, explained and reconcilable.
Tests: history keeps both entries, `reconcile()` stays empty, concurrent reversals post once, a reversal-of-reversal is rejected,
an id clash releases the claim, and a seeded property test with 2,000 transfers plus random reversals reconciles to zero per currency.

### Pattern reuse across the eight systems
| Pattern | Systems | Production equivalent |
|---|---|---|
| Idempotent claim (`putIfAbsent` / key set) | transfer, shortener, ledger (+ reversal) | `UNIQUE` constraint + stored response |
| Versioned immutable snapshot | FX, load balancer backends | config service / rate feed with versions |
| Ordered locks for multi-entity atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) | transfer, rate limiter (client -> global) | row locks in id order; partitioned single writer |
| Append-only journal + projection | ledger | ledger table + balance table, nightly reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) |
| Explicit rounding policy | cart, subscription, FX | documented per product, tested to the penny |

## In-memory vs production
Every system here is correct **inside one JVM**. None survives a restart, and none coordinates across instances. In production:
balances and idempotency keys live in a database with constraints; events leave via an outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل); rate-limit state lives in a shared store
with an explicit fail-open or fail-closed policy; FX quotes (عرض سعر صالح لفترة محددة) are persisted for audit (التدقيق). Say this out loud in the interview, then explain the mapping.

## Misconceptions (BAD/GOOD, tested)

The intuitive version of each idea below is wrong in a way that compiles and often passes simple tests. Each row has a BAD/GOOD pair in `com.revolut.buildit.p10_misconceptions` and a test that shows the BAD version failing. Full explanations, simple examples, fixes and a module takeaway: [misconceptions.md](misconceptions.md).

| # | Problem | The intuition | What actually happens | Rule |
|---|---|---|---|---|
| 1 | URL shortener | hash(url) is a unique code | `"Aa"` and `"BB"` collide; links overwritten | Counter/sequence + base62 |
| 2 | Load balancer | `counter++ % n` | Overflow (تجاوز السعة الرقمية) ⇒ negative index after 2³¹ requests | `Math.floorMod` |
| 3 | Currency exchange | Round after each step | 8.45 instead of 8.44 | Full precision (الدقة: عدد الأرقام المعنوية), round once |
| 4 | Subscriptions | next = previous + 1 month | 31st becomes the 28th forever | `anchor.plusMonths(n)` |
| 5 | Ledger | Entries update balances one by one | Debit (قيد خصم من الحساب) without credit | Balanced transactions only |
| 6 | Rate limiter | `lastRefill = now` | A steady client is starved forever | Carry the remainder |

## Common pitfalls
- Designing before stating invariants and policies (rounding, time zone, idempotency window).
- Holding a global lock for everything: correct, but it fails the "how does this scale?" follow-up.
- Editing or deleting ledger history to "fix" mistakes.
- Using random short codes or ids where uniqueness or unguessability matters, without saying which property you need.
- Forgetting the concurrency test, or writing one that sleeps.

## Checklist
- [ ] Requirements -> invariants -> data model -> concurrency -> tests -> trade-offs, in that order.
- [ ] Every money path has an exact-penny test and a concurrency test with conservation.
- [ ] Policies (rounding, time, idempotency, fail-open/closed) are explicit in code and docs.
- [ ] Production mapping prepared (DB, outbox, shared state, observability (قابلية المراقبة عبر السجلات والمقاييس والتتبع)).

---

## Practice exercises
How to practise: Build It conditions (60 minutes: requirements, invariants, code, tests). Copy the acceptance test, delete the
reference solution, implement, then compare with `com.revolut.buildit.p09_practice`.

### Exercise 1 - Smooth weighted round robin (`p09_practice.Exercise1WeightedRoundRobin`)
**Prompt.** "Route payment traffic across providers in proportion to configured weights (50/30/20), without sending bursts to one
provider. Weight 0 disables a provider."
**Requirements.**
1. Smooth WRR (the nginx algorithm): add each weight to its current value, pick the largest, subtract the total from the winner.
2. Weights 5/1/1 give exactly `A A B A C A A`; 1,000 picks with 5/3/2 give exactly 500/300/200; never 3 A's in a row.
3. Thread-safe (آمن عند الاستخدام من عدة خيوط معاً) and exact under 8 threads (24,000 picks at 2:1 give 16,000/8,000).
4. Reject all-zero weights and duplicate names.
**Hints.** The state update touches every backend, so it is a compound action: synchronise `next()`.
**Acceptance tests.** `PracticeTest#exercise1_smoothInterleavingAndExactRatios`, `#exercise1_exactUnderConcurrencyAndValidation`.
**Talking points.** Dynamic weights from health and approval rates; least-cost routing; sticky routing for refunds (استرداد المبلغ للعميل) (same acquirer (بنك التاجر الذي يحصّل مدفوعات البطاقات)).

### Exercise 2 - Server-side FX quote book (`p09_practice.Exercise2QuoteBook`)
**Prompt.** "Customers get an FX quote valid for 30 seconds and can execute it once. Clients must not be able to change the price."
**Requirements.**
1. `issue` stores the quote (terms, buy amount rounded DOWN, expiry) under an unguessable id.
2. `execute(id)` returns EXECUTED once; then ALREADY_USED; UNKNOWN_QUOTE for forged ids; EXPIRED at or after expiry.
3. 64 concurrent executions of one quote (a double tap or replay) execute exactly once.
4. `purgeExpired` removes stale quotes.
**Hints.** `ConcurrentHashMap.remove(id)` is an atomic claim; only one caller gets the quote.
**Acceptance tests.** `PracticeTest#exercise2_executeByIdOnceBeforeExpiry`, `#exercise2_doubleTapExecutesOnce`.
**Talking points.** Why this fixes the forged-quote bug found in `CurrencyExchange`; persisting quotes for best-execution audit; hedging exposure when quotes are issued.
