# 09 - From kata to production: what changes

A kata proves you can write correct code in one JVM. Interviewers for senior roles then ask: *"What would you change to run
this at Revolut scale?"* This guide is the structured answer.

## 1. Source of truth moves to the database
| Kata mechanism | Production replacement | Guarantee it gives |
|---|---|---|
| `synchronized` / `ReentrantLock` around balance | conditional `UPDATE` or `SELECT ... FOR UPDATE` in a transaction | atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) across all service instances |
| `ConcurrentHashMap` idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) map | table with `UNIQUE(idempotency_key)` + TTL (مدة الصلاحية قبل الحذف التلقائي) cleanup | exactly-once (مرة واحدة بالضبط) effect per key, survives restarts |
| Lock ordering by account id | lock rows in id order inside the transaction | no DB deadlocks (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) between opposite transfers |
| In-memory transaction list | append-only (إلحاق فقط: لا تعديل ولا حذف) `ledger_entry` table (double entry) | audit trail (سجل تدقيق لا يُعدَّل), reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك), regulatory retention |

> In-memory locks never protect you across processes. Two pods running the kata code would both approve a withdrawal.

## 2. Events and integration
- Write domain events (حدث مجال: شيء مهم حدث في العمل) to an **outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل)** table in the same transaction (module15 P16), and relay them to the broker.
- Consumers are **idempotent** (dedup (إزالة التكرار) table in their own transaction) and tolerate **reordering** (version or sequence checks).
- Per-account ordering comes from partitioning by account id (module15 P17 is the in-process equivalent).

## 3. Resilience
- Every outbound call has a timeout (مهلة زمنية قصوى), bulkhead (عزل الموارد كحواجز السفينة لمنع انتشار العطل), circuit breaker (قاطع الدائرة: يوقف الاستدعاءات مؤقتاً لخدمة متعطلة) and bounded retries (إعادة المحاولة) with jitter (عشوائية في التأخير لمنع تزامن المحاولات) (modules 08, 12).
- Timeouts on money movement are **unknown outcomes**: query status by idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة), or reconcile; never assume failure.
- Graceful degradation (تدهور تدريجي مقبول بدلاً من الانهيار): serve cached FX rates (سعر صرف العملة) with an explicit staleness limit; queue non-critical notifications.

## 4. Observability
- Metrics: request rate, error rate, p50/p99 latency (زمن الاستجابة), queue depths, pool saturation, retry and rejection counts, outbox lag.
- Logs: structured, correlation id (معرّف ترابط لتتبع الطلب عبر الخدمات) on every line, **no PANs/IBANs/secrets** (module08 `LogSanitizer`), no balances in messages.
- Tracing across async hops (module09 context propagation (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط), module13 `ScopedValue`).
- Alerts on business signals too: reconciliation breaks, unknown-outcome backlog, dead letters.

## 5. Security and regulatory concerns
- **Separation of duties (فصل المهام بين الأشخاص)** for high-value or manual operations (module01 maker-checker (مُنشئ ومُراجع: موافقة شخصين مختلفين)).
- **Least privilege (أقل صلاحيات لازمة لأداء المهمة)** for services and operators; audit (التدقيق) every privileged action with who, what, when and why.
- **Data minimisation and retention:** keep what regulation requires (ledger (دفتر الأستاذ: السجل المحاسبي للقيود): years), delete or anonymise the rest (GDPR).
- **Integrity:** append-only ledger, no `UPDATE` of posted entries; corrections are new reversing entries.

## 6. Scalability and performance
- Hot accounts (large merchants (التاجر)) serialise on one row. Use sub-accounts/sharded balances, or batch credits.
- Virtual threads (خيوط افتراضية خفيفة تديرها JVM) (Java 21) for I/O-bound handlers, with semaphores sized to DB pools (module13).
- Measure with load tests at the target percentile, and profile with JFR before tuning (module14).

## Interview answer template
1. "In this kata the invariant (ثابت يجب أن يبقى صحيحاً دائماً) is guarded by X in one JVM."
2. "In production the source of truth is the DB: I'd enforce it with Y (constraint / conditional update / row lock)."
3. "Events go through an outbox; consumers are idempotent."
4. "Calls out are bounded by timeouts, bulkheads and breakers; timeouts become unknown outcomes and are reconciled."
5. "I'd monitor A, B, C and alert on reconciliation breaks."
