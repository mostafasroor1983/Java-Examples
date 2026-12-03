# Module 16: live-coding kata traps

Code: `com.revolut.interview.p06_misconceptions`. Proof: `MisconceptionsTest`.
In a 45-minute kata, interviewers watch for these. Say each edge case (حالة حدّية نادرة) out loud and write a test for it
before the interviewer asks.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `BigDecimal.divide` just works | `ArithmeticException` for 100 / 3 | Scale + rounding + remainder plan |
| 2 | A self-transfer is a normal transfer | Account gains the amount | Reject `from == to` |
| 3 | Callers pass sensible amounts | `withdraw(-50)` adds money | Validate, or a `PositiveAmount` type |
| 4 | `map.put` to open an account is fine | Re-opening wipes the balance | `putIfAbsent` + explicit duplicate rule |
| 5 | `null` for "not found" is simple | NPE *after* the debit (قيد خصم من الحساب) | Validate everything, then mutate |

---

## 1. "BigDecimal.divide just works"

**Why the intuition fails.** Without a scale, `divide` must be exact, and 1/3 is not.

```java
total.divide(BigDecimal.valueOf(3), 2, RoundingMode.DOWN);    // 33.33
// 3 × 33.33 = 99.99, so the leftover 0.01 goes to one share
```

Say: "I'll use HALF_EVEN (تقريب المصرفيين: التعادل يذهب للرقم الزوجي) (banker's rounding) for one-off amounts. For splits I round down and allocate the
remainder so the parts sum to the total." Code: `M01BigDecimalDivide`.

## 2. "A transfer to the same account is just a normal transfer"

**Why the intuition fails.** Read-both-then-write-both code overwrites its own debit when `from == to`.
With locks, the same case causes a *self-deadlock* if the lock isn't reentrant (قابل لإعادة الدخول: يمكن للخيط نفسه أخذ القفل مرة أخرى). Code: `M02SelfTransfer`.

## 3. "Callers will only pass sensible amounts"

**Why the intuition fails.** `balance >= -50` is always true, and `balance - (-50)` adds money.

**Fix.** Use a value type that can't hold an invalid amount (`PositiveAmount`, `Money` with a currency).
The check runs once, at construction, and every method after that is safe. Code: `M03NegativeAmounts`.

## 4. "openAccount with map.put is fine"

**Why the intuition fails.** A retried (إعادة المحاولة) request or a duplicate id replaces the existing account.

**Fix.** `putIfAbsent`, then decide what a duplicate means: an error, or return the existing account
(an idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) create). Code: `M04SilentOverwrite`.

## 5. "Returning null for not-found is simple"

**Why the intuition fails.** The NPE happens wherever the null is first used, possibly after you already
changed state. Here 40 is debited and never credited.

**Fix.** Look up and validate **all** inputs first, then perform the mutations (failure atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ)). Use
`Optional` for queries and a domain exception for commands. Code: `M05NullForNotFound`.

---

## Hard topics, made simple

- **The kata checklist:** money type (`BigDecimal` with a fixed scale, or `long` cents) → value objects (كائن قيمة: يُعرَّف بقيمته لا بهويته)
  (`AccountId`, `Money`) → validation (null, ≤ 0, same account, unknown account, currency mismatch,
  insufficient funds) → thread safety (آمن عند الاستخدام من عدة خيوط معاً) (lock ordering by id, or a single writer) → idempotency (request
  id) → tests for each.
- **Thread-safe transfer in one breath:** "Lock both accounts in id order, check funds, debit, credit,
  release in `finally`. Ordering prevents deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر), and both locks make it atomic for readers who also lock."
- **What to say about scaling:** "In one JVM, locks. With several instances, the database is the source
  of truth: conditional updates or optimistic versions, a unique key on the request id, and an outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل)
  for events."

## Module takeaway

Live-coding is graded on **edge cases and invariants (ثابت يجب أن يبقى صحيحاً دائماً)**. List them first, encode as many as possible in
types (`PositiveAmount`, `AccountId`), validate before mutating, and show a test for each.
