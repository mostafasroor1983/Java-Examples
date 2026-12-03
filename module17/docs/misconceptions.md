# Module 17: build-it design traps

Code: `com.revolut.buildit.p10_misconceptions`. Proof: `MisconceptionsTest`.
Each trap is in the "obvious" first version of a build-it problem. Spotting it early is what separates a
senior answer.

| # | Problem | The intuition | What actually happens | Rule |
|---|---|---|---|---|
| 1 | URL shortener | hash(url) is a unique code | `"Aa"` and `"BB"` collide; links overwritten | Counter/sequence + base62 |
| 2 | Load balancer (موازنة الحمل بين عدة خوادم) | `counter++ % n` | Overflow (تجاوز السعة الرقمية) ⇒ negative index after 2³¹ requests | `Math.floorMod` |
| 3 | Currency exchange | Round after each step | 8.45 instead of 8.44 | Full precision (الدقة: عدد الأرقام المعنوية), round once |
| 4 | Subscriptions | next = previous + 1 month | 31st becomes the 28th forever | `anchor.plusMonths(n)` |
| 5 | Ledger (دفتر الأستاذ: السجل المحاسبي للقيود) | Entries update balances one by one | Debit (قيد خصم من الحساب) without credit | Balanced transactions only |
| 6 | Rate limiter (تحديد المعدل: حد لعدد الطلبات في فترة) | `lastRefill = now` | A steady client is starved forever | Carry the remainder |

---

## 1. URL shortener: "a hash of the URL is a unique code"

**Why the intuition fails.** Hashes collide by definition (pigeonhole), and with 32 bits the birthday
paradox makes a collision (تصادم: مفتاحان في الخانة نفسها) likely after about 77k URLs. `String.hashCode` collides on purpose-built inputs
(`"Aa"`/`"BB"`).

**Fix.** Use unique-by-construction ids: a DB sequence, or id ranges reserved per instance (e.g. 1000 at a
time), encoded in base62 (7 characters ≈ 3.5 trillion codes). If codes must not be guessable, encrypt or shuffle
the counter rather than hashing (التجزئة: تحويل المفتاح إلى رقم) the URL. Code: `M01HashCodeAsShortCode`.

## 2. Load balancer: "counter++ % n is round robin"

**Why the intuition fails.** `int` overflows after 2,147,483,647 requests, and in Java `negative % n` is
negative, so `servers.get(-1)` throws. At 25k rps that takes about a day, so it never shows up in tests.

**Fix.** `Math.floorMod(counter.getAndIncrement(), n)`. Also handle servers being added or removed by
taking a snapshot (لقطة متسقة للحالة في لحظة واحدة) of the list for each request. Code: `M02RoundRobinOverflow`.

## 3. Currency exchange: "rounding each step costs only a cent"

**Why the intuition fails.** Each rounding adds up to ±0.005, and the errors compound across conversion
legs and millions of trades. The quote and the charge then differ, and reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) breaks.

```
10.00 EUR × 1.0857 = 10.857 → 10.86 USD × 0.7777 = 8.4458 → 8.45 GBP    (BAD)
10.00 EUR × 1.0857 × 0.7777 = 8.4434889 → 8.44 GBP                      (GOOD)
```

Code: `M03RoundingEachStep`.

## 4. Subscriptions: "next billing date = previous + 1 month"

**Why the intuition fails.** `plusMonths` clamps (Jan 31 → Feb 28), and chaining from the clamped date
never recovers (Mar 28, Apr 28…).

**Fix.** Store the anchor and compute `anchor.plusMonths(n)`. Also decide time zones (bill at local
midnight of the *customer's* zone) and idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) (one charge per `(subscription, period)` with a
unique key). Code: `M04BillingDateDrift`.

## 5. Ledger: "a ledger is a list of entries"

**Why the intuition fails.** Double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه)'s invariant (ثابت يجب أن يبقى صحيحاً دائماً) is *per transaction*: postings (ترحيل: قيد يُسجَّل على حساب في الدفتر) sum to zero. If you
accept postings one at a time, a crash between debit and credit unbalances the books.

**Fix.** `record(List<Posting>)` validates `sum == 0` and appends all postings atomically (one DB
transaction). Never update or delete postings; correct mistakes with *reversal (عكس القيد بقيد مقابل بدلاً من حذفه)* transactions.
Balances are derived (or cached) from postings. Code: `M05UnbalancedPostings`.

## 6. Rate limiter: "refill = elapsed / period, lastRefill = now"

**Why the intuition fails.** Integer division throws the fractional progress away, and moving `lastRefill`
to `now` loses it permanently. A client calling every 600 ms at 1 token/s never gets a token.

**Fix.** `lastRefill += tokensAdded × period`, or compute with fractional tokens (double, or nanosecond
precision). Code: `M06TokenBucketRefill`.

---

## Hard topics, made simple

- **Id generation at scale.** Options: DB sequence (simple, a central bottleneck (عنق الزجاجة الذي يحد الأداء)), id ranges per instance
  (fast, leaves gaps), Snowflake ids (time + machine + sequence: sortable, need clock care), random
  UUIDv4 (no coordination, 122 bits, not sortable, poor B-tree locality) or UUIDv7 (time-ordered).
- **Consistent hashing (التجزئة المتسقة: إضافة عقدة تنقل جزءاً صغيراً من المفاتيح)** (for sticky load balancing or sharding (تقسيم البيانات على عدة خوادم)): adding a node moves only about `1/n` of the
  keys instead of nearly all. Virtual nodes smooth out the distribution.
- **Money pipelines.** Keep full precision internally, round once per *customer-visible* amount with a
  documented mode, and store the rate and rounding used next to every conversion so reconciliation
  can reproduce it.

## Module takeaway

Build-it problems hide **time (dates, refills), scale (overflow, collisions) and money (rounding,
balancing)** traps. For each component, name the invariant ("codes are unique", "transactions sum to
zero", "N per second over any window") and show where the code enforces it.
