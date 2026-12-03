# Module 15: misconceptions behind concurrency interview problems

Code: `module15.p19_misconceptions`. Proof: `MisconceptionsTest`.
Interviewers use these problems because the obvious solution contains one of these traps. Name the
trap before the interviewer does.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | Idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) = same key, same response | A reused key confirms the wrong payment | Store and compare a request fingerprint |
| 2 | `LinkedHashMap` + `removeEldestEntry` = LRU | The hottest entry is evicted (FIFO) | `accessOrder = true` |
| 3 | A fixed window (نافذة زمنية ثابتة تبدأ من جديد كل فترة) enforces N/s | 2N requests within 2 ms at the boundary | Sliding log / token bucket (دلو الرموز: رصيد يُعاد ملؤه بمعدل ثابت) |
| 4 | Save, then publish, is consistent | Broker down ⇒ event lost forever | Transactional outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل) + relay |
| 5 | Retry (إعادة المحاولة) after a fixed delay | Synchronised retry waves | Exponential backoff (تأخير أُسّي متزايد بين المحاولات) + cap + full jitter (عشوائية في التأخير لمنع تزامن المحاولات) |
| 6 | Pool order = processing order | Withdrawal overtakes a deposit | Per-key lanes (partitioning) |

---

## 1. "Idempotency means: same key, return the stored response"

**Why the intuition fails.** The key is supplied by the client and can be reused by mistake. A different
request under the same key must not get the old confirmation.

**Fix.** Store `(key → request fingerprint, response)`. The fingerprint is a hash of the canonical body.

| Request | Response |
|---|---|
| new key | process, store, return |
| same key, same fingerprint | replay the stored response (don't process again) |
| same key, different fingerprint | **422/409**, reject |
| same key, still in progress | 409 "in progress", or wait |

Code: `M01IdempotencyPayload`.

## 2. "LinkedHashMap with removeEldestEntry is an LRU"

**Why the intuition fails.** The default order is *insertion*, so you get FIFO. Only
`new LinkedHashMap<>(16, 0.75f, true)` moves an entry to the end on `get`.
It's also not thread-safe (آمن عند الاستخدام من عدة خيوط معاً): in an interview, wrap it with a lock and say "Caffeine in production".
Code: `M02LruAccessOrder`.

## 3. "A fixed-window counter enforces N per second"

**Why the intuition fails.** The counter resets at `t = 1000`. N requests at `999` plus N at `1000` are all
accepted.

| Algorithm | Memory | Accuracy | Bursts |
|---|---|---|---|
| Fixed window | O(1) | up to 2× at edges | edge bursts |
| Sliding log | O(N) | exact | none |
| Sliding window (نافذة منزلقة تتحرك مع الزمن) counter | O(1) | approximate | small |
| Token bucket (خانة في جدول التجزئة) | O(1) | exact average | up to bucket size (by design) |

Code: `M03FixedWindowBurst`.

## 4. "Save to the DB, then publish the event"

**Why the intuition fails.** Two systems can't commit atomically without a distributed transaction. A crash
or broker outage (انقطاع الخدمة) between the two lines leaves a payment with no event. That means no ledger (دفتر الأستاذ: السجل المحاسبي للقيود) posting (ترحيل: قيد يُسجَّل على حساب في الدفتر) and
no notification.

**Fix (transactional outbox).** In one DB transaction, insert the payment *and* an `outbox` row. A relay
(a poller, or CDC (التقاط تغييرات قاعدة البيانات وبثها كأحداث) such as Debezium) publishes outbox rows and deletes or marks them only after the broker
acks. Delivery is at-least-once (مرة واحدة على الأقل، وقد يتكرر), so **consumers must deduplicate**. Code: `M04DualWrite`.

## 5. "Retry after a fixed delay"

**Why the intuition fails.** All clients failed together and retry together, so the recovering service
gets the full load in waves.

```
delay(attempt) = random(0, min(cap, base × 2^attempt))      // exponential backoff with full jitter
```

Also cap the attempts, retry only transient errors (module08) and use a retry budget across the service.
Code: `M05RetryWithoutJitter`.

## 6. "Events submitted in order are processed in order"

**Why the intuition fails.** A multi-threaded pool gives no ordering between tasks. One slow task lets
later tasks for the *same* account overtake it.

**Fix.** Route by key: `lane = floorMod(accountId.hashCode(), n)`, with each lane single-threaded. This is
what Kafka partitions do: order within a key, parallelism across keys. Code: `M06PerKeyOrdering`.

---

## Hard topics, made simple

- **Exactly-once (مرة واحدة بالضبط) is a property of the *effect*, not the delivery.** Networks give at-most-once (مرة واحدة على الأكثر، وقد يضيع) or
  at-least-once delivery. "Exactly once" means at-least-once delivery plus idempotent processing
  (a dedup (إزالة التكرار) table, unique constraints (قيد تفرّد يمنع تكرار القيمة في قاعدة البيانات), conditional updates).
- **Where do you lock?** Inside one JVM: locks or atomics. Across instances: the database (`SELECT … FOR
  UPDATE`, optimistic `version` columns, conditional `UPDATE … WHERE balance >= :amt`) or a partitioned
  single writer. Interviewers expect you to say why an in-memory lock is not enough with 3 replicas.
- **Back-pressure.** Every queue between components needs a bound and a policy when it's full (reject,
  shed, block). Unbounded queues turn overload into out-of-memory errors.

## Module takeaway

Most interview "concurrency" problems are about **identity (idempotency), time (windows, backoff) and
order (per-key lanes)**. State the invariant (ثابت يجب أن يبقى صحيحاً دائماً) first, then pick the smallest mechanism that keeps it across
threads, retries and crashes.
