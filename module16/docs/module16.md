# Module 16 - Revolut Interview Prep

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `com.revolut.interview`. Tests use JUnit 5.10.0 + AssertJ 3.24.2.

## Overview
The capstone for live coding: four katas that fintech interviewers use repeatedly (account, transfer, payment lifecycle,
rate limiter (تحديد المعدل: حد لعدد الطلبات في فترة)). Each comes with a guide (`docs/02`-`05`), production-quality code and tests, including randomized concurrency
stress tests. Guide `09_production_hardening.md` answers the inevitable follow-up: *"how would this run in production?"*

## Learning objectives
- Deliver a correct, thread-safe (آمن عند الاستخدام من عدة خيوط معاً), tested solution in about 45 minutes while narrating invariants (ثابت يجب أن يبقى صحيحاً دائماً) and trade-offs (مفاضلة بين مزايا وعيوب).
- Prove correctness with concurrency tests (latches, exact totals, repeated runs), not with hope.
- Explain the gap between an in-memory kata and a distributed, regulated production system.

## Prerequisites
- Modules 01-04 (design, value objects (كائن قيمة: يُعرَّف بقيمته لا بهويته), collections), 08 (errors), 09-12 (concurrency), 15 (problem patterns).

## Java version notes
Compiled with `--release 17` (records, switch expressions, `instanceof` patterns). Tests use JUnit 5.10 and AssertJ 3.24.
Nothing requires Java 20/21. If asked, mention that Java 21 virtual threads (خيوط افتراضية خفيفة تديرها JVM) would change the *serving* model but not these invariants.

## Guide index
| Guide | Topic |
|---|---|
| `01_interview_format.md` | format, timing, how you are scored |
| `02`-`05` | one kata each, with a "Deeper dive" covering edge cases (حالة حدّية نادرة), limitations and production notes |
| `06_concurrency_checklist.md`, `07_testing_checklist.md` | what to walk through before saying "done" |
| `08_system_design_talking_points.md` | design round |
| `09_production_hardening.md` | **new**: from kata to production (DB, outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل), resilience (المرونة والتعافي من الأعطال), observability (قابلية المراقبة عبر السجلات والمقاييس والتتبع), regulation) |

| Package | Kata | Guide |
|---|---|---|
| `p01_bank` | account with invariants, `Money`, `AccountId`, `Bank` registry | `docs/02_bank_account_kata.md` |
| `p02_bankTransfer` | atomic, idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة), deadlock-free transfer | `docs/03_bank_transfer_kata.md` |
| `p03_payment` | create/authorise/capture/refund with fraud (الاحتيال) checks and a clock | `docs/04_payment_service_kata.md` |
| `p04_ratelimiter` | fixed window (نافذة زمنية ثابتة تبدأ من جديد كل فترة), sliding log, token bucket (دلو الرموز: رصيد يُعاد ملؤه بمعدل ثابت) behind `RateLimiter` | `docs/05_rate_limiter_kata.md` |

Read `01_interview_format.md` first, then `06_concurrency_checklist.md` and `07_testing_checklist.md`; `08_system_design_talking_points.md` is for the design round.

## BAD vs GOOD (the things that fail candidates)
```java
// BAD: double for money, exceptions for expected outcomes, locking on `this`, get-then-put
double balance; if (balance >= amount) balance -= amount; else throw new RuntimeException();
// GOOD: BigDecimal value object, typed result, private lock, atomic claim
Money balance; synchronized (lock) { if (balance.compareTo(amount) < 0) throw new InsufficientFundsException(...); balance = balance.minus(amount); }
processed.putIfAbsent(requestId, placeholder);
```

## Key Takeaways
- State invariants first; design the lock/CAS around them; test them under N threads.
- Idempotency is a first-class requirement for any money-moving API.
- Lock ordering by id is the default answer to two-account atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) in memory; sagas/outbox in distributed systems.
- Inject clocks; your rate limiter and payment timestamps become unit-testable in milliseconds.
- Typed results for expected outcomes, exceptions for programmer errors, AssertJ for readable tests.

## Cheat Sheet
| Kata | Must-have | Nice-to-have |
|---|---|---|
| Account | positive amounts, no overdraft (سحب على المكشوف: رصيد سالب مسموح), history, thread-safe | overdraft limit, statement paging |
| Transfer | atomic, ordered locks, idempotent, conserved total | tryLock/back-off, saga (سلسلة معاملات محلية مع خطوات تعويض عند الفشل) discussion |
| Payment | state machine, fraud checks, money movement, clock | partial capture, async fraud with timeout (مهلة زمنية قصوى) |
| Rate limiter | per-key, exact under concurrency, injected clock | distributed (Redis), 429 + Retry-After |

## 10 Interview Q&A
1. **How do you prevent deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) when transferring between two accounts?** Acquire locks in a global order (account id) or use `tryLock` with timeout and retry (إعادة المحاولة); never nest in argument order.
2. **How do you make a transfer idempotent?** Client-supplied request id, atomically claimed (`putIfAbsent` / unique constraint (قيد تفرّد يمنع تكرار القيمة في قاعدة البيانات)); replay returns the stored outcome.
3. **Why return a `TransferResult` instead of throwing?** Insufficient funds is an expected business outcome; typed results force callers to handle it and keep stack traces for real bugs.
4. **Why is `Money` a record with normalised scale?** Equality and hashing (التجزئة: تحويل المفتاح إلى رقم) must treat 1.0 and 1.00 as the same; currency safety belongs in the type.
5. **How does the payment hold work?** Authorise withdraws from the customer (hold); capture credits the merchant (التاجر); refund (استرداد المبلغ للعميل) from AUTHORISED releases the hold without touching the merchant.
6. **Fixed window vs sliding vs token bucket (خانة في جدول التجزئة)?** O(1)/approximate vs O(N)/exact vs O(1)/bursty-exact; choose by memory, fairness and burst tolerance.
7. **How do you test concurrency deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل)?** Latches to start together and to await completion with a timeout, exact totals, injected clocks; never sleeps.
8. **Where does the fraud check belong?** Behind an interface, composed as a list, evaluated before funds move; failures produce DECLINED with a reason.
9. **What would change for a distributed deployment?** Per-account partitioning, DB constraints for idempotency, outbox for events, sagas for cross-shard transfers.
10. **How do you handle a provider timeout during authorise?** Treat as unknown: do not approve; mark for reconciliation/manual review and query the provider by idempotency reference.

## Exercises for the reader
1. Add an overdraft facility to `Account` and keep every test green.
2. Make `TransferService` emit an event list (outbox) and prove exactly one event per completed transfer under concurrency.
3. Implement a `RedisLikeFixedWindow` using a `ConcurrentHashMap<String, Long>` with TTL (مدة الصلاحية قبل الحذف التلقائي) semantics and compare with `FixedWindowRateLimiter`.

---

## Production deep dive

### New tests
| Test | Proves |
|---|---|
| `p02_bankTransfer.TransferServiceStressTest` (`@RepeatedTest(3)`) | 8 threads x 1,500 random transfers over 6 accounts, each request sent twice: no deadlock, money conserved, no overdraft, each request completes once, transaction history replays to the balance |
| `p03_payment.PaymentServiceConcurrencyTest` | 16 concurrent captures (and refunds) of one payment: exactly one wins. 50 parallel authorisations against limited funds: exactly `floor(100/7) = 14` succeed |

### Kata limitations worth raising yourself (APIs intentionally unchanged)
| Kata | Limitation | Production fix |
|---|---|---|
| `Account` | balance appears in the exception message | stable error code, no amounts or balances in messages |
| `TransferService` | idempotency map unbounded; in-flight duplicate indistinguishable from completed | TTL'd idempotency table + status endpoint |
| `TransferService` | same request id + different payload (حمولة الطلب: البيانات المرسلة) = `DUPLICATE` | reject a payload conflict (module15 P05) |
| `PaymentService.create` | silently returns the existing payment for a different amount | compare payloads, return a conflict |
| all | one JVM only | DB constraints and transactions, outbox, partitioning (guide 09) |

```mermaid
flowchart LR
    K[Kata: in-memory, one JVM] -->|source of truth| DB[(DB: constraints, row locks, ledger)]
    K -->|events| O[Outbox, broker, idempotent consumers]
    K -->|calls out| R[timeouts, bulkhead, breaker, retry + jitter]
    K -->|ops| M[metrics, sanitised logs, traces, reconciliation alerts]
```

## Misconceptions (BAD/GOOD, tested)

The intuitive version of each idea below is wrong in a way that compiles and often passes simple tests. Each row has a BAD/GOOD pair in `com.revolut.interview.p06_misconceptions` and a test that shows the BAD version failing. Full explanations, simple examples, fixes and a module takeaway: [misconceptions.md](misconceptions.md).

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `BigDecimal.divide` just works | `ArithmeticException` for 100 / 3 | Scale + rounding + remainder plan |
| 2 | A self-transfer is a normal transfer | Account gains the amount | Reject `from == to` |
| 3 | Callers pass sensible amounts | `withdraw(-50)` adds money | Validate, or a `PositiveAmount` type |
| 4 | `map.put` to open an account is fine | Re-opening wipes the balance | `putIfAbsent` + explicit duplicate rule |
| 5 | `null` for "not found" is simple | NPE *after* the debit (قيد خصم من الحساب) | Validate everything, then mutate |

## Common pitfalls in live coding
- Starting to type before stating invariants and asking about concurrency and money representation.
- No test for the concurrent path, or a test that sleeps instead of using latches.
- Exceptions for expected business outcomes; or the reverse, swallowing programmer errors into a status code.
- Claiming that the in-memory solution "guarantees exactly once" across services. It does not.

## Checklist before you say "done"
- [ ] Invariants stated and tested (including under N threads).
- [ ] Idempotency, lock ordering and failure atomicity discussed.
- [ ] Clock injected; no sleeps in tests.
- [ ] Production follow-ups ready: DB, outbox, resilience, observability, security (guide 09).

---

## Practice exercises
How to practise: treat each as a live-coding round (45 minutes, tests first). Copy the acceptance test, delete the reference
solution, implement, then compare with `com.revolut.interview.p05_practice`.

### Exercise 1 - Arranged overdraft with a one-off fee (`p05_practice.Exercise1OverdraftAccount`)
**Prompt.** "Extend the bank account so the balance can go negative down to an overdraft limit. Charge a fee the first time the
customer goes overdrawn."
**Requirements.**
1. A withdrawal that would end below `-limit` is DECLINED and changes nothing.
2. When the balance crosses from >= 0 to < 0, a flat fee is charged **in the same critical section (المقطع الحرج الذي يحميه القفل)**; staying overdrawn charges no more fees.
3. The fee may not push the balance beyond the limit (the withdrawal is declined instead).
4. The statement records DEPOSIT, WITHDRAWAL and OVERDRAFT_FEE entries; amounts with more than 2 decimals are rejected.
5. 8 threads x 100 withdrawals of 1 with balance 100 and limit 100: exactly 200 succeed, final balance -100.00.
**Hints.** Compute everything (after, crossing, after-fee) before mutating; a private lock object.
**Acceptance tests.** `PracticeTest#exercise1_overdraftLimitAndOneOffFee`, `#exercise1_feeCannotPushBeyondLimit`, `#exercise1_concurrentWithdrawalsRespectTheLimit`.
**Talking points.** Daily overdraft interest accrual (استحقاق الفائدة تدريجياً), regulatory caps on fees, and notifying the customer before the fee.

### Exercise 2 - Statement pagination with an opaque cursor (`p05_practice.Exercise2StatementPager`)
**Prompt.** "Return the newest transactions first, 20 at a time, so that scrolling never shows duplicates even while new
transactions arrive."
**Requirements.**
1. A monotonically increasing sequence per transaction; thread-safe appends (8 x 250 gives 2,000 unique sequences).
2. `page(cursor, size)` returns items older than the cursor (مؤشر يحدد موضع الصفحة التالية), newest first; `olderCursor` is empty on the last page.
3. The cursor is opaque (versioned Base64); malformed or tampered cursors are rejected; size must be 1..100.
**Hints.** Encode `"v1:" + seq`; never trust the client to send a raw offset.
**Acceptance tests.** `PracticeTest#exercise2_newestFirstAndStableUnderAppends`, `#exercise2_rejectsBadCursorsAndSizes`, `#exercise2_concurrentAppendsGiveUniqueSequences`.
**Talking points.** In SQL: `WHERE seq < :cursor ORDER BY seq DESC LIMIT :n` on an index; sign cursors (HMAC (توقيع بمفتاح سري يثبت سلامة الرسالة ومصدرها)) if they encode anything sensitive.
