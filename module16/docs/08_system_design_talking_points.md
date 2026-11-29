# 08 - System design talking points (payments at Revolut scale)

Ledger (دفتر الأستاذ: السجل المحاسبي للقيود)
- Double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه): every movement is a debit (قيد خصم من الحساب) and a credit; the sum of a transaction's legs is zero.
- Append-only (إلحاق فقط: لا تعديل ولا حذف) journal; balances are projections (cached, rebuildable). Reconcile nightly.
- Idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة) on every write API; unique constraint (قيد تفرّد يمنع تكرار القيمة في قاعدة البيانات) in the DB is the final guard.

Exactly-once (مرة واحدة بالضبط) and the outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل)
- Write the business row and an outbox event in one DB transaction; a relay publishes to Kafka; consumers deduplicate by event id (module15 P06).
- Retries (إعادة المحاولة) everywhere assume at-least-once (مرة واحدة على الأقل، وقد يتكرر); design handlers to be idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة).

Consistency choices
- Strong consistency per account (single writer / partition by account id); eventual consistency (اتساق نهائي: تتطابق النسخ بعد مدة) across accounts via saga (سلسلة معاملات محلية مع خطوات تعويض عند الفشل) (reserve -> confirm -> release).
- Optimistic locking (قفل متفائل: التحقق من رقم الإصدار عند الحفظ) (`version` column) for low contention (تنافس الخيوط على المورد نفسه); pessimistic `SELECT ... FOR UPDATE` for hot accounts.

Scaling
- Shard by customer/account id; keep both legs of a transfer on the same shard when possible, otherwise saga.
- Hot keys (مفتاح ساخن يتلقى معظم الحمل) (merchant (التاجر) payout (صرف مبلغ إلى المستفيد) accounts): batch credits, or sub-accounts aggregated asynchronously.
- Rate limiting (تحديد المعدل: حد لعدد الطلبات في فترة) at the edge (module16 limiters), bulkheads (عزل الموارد كحواجز السفينة لمنع انتشار العطل) per downstream (الخدمة التالية التي نستدعيها) (module11), circuit breakers (قاطع الدائرة: يوقف الاستدعاءات مؤقتاً لخدمة متعطلة) (module08).

Resilience (المرونة والتعافي من الأعطال)
- Timeouts (مهلة زمنية قصوى) on every call, bounded retries with jitter (عشوائية في التأخير لمنع تزامن المحاولات), fallbacks (بديل احتياطي عند الفشل) that route to manual review rather than silently approving.
- Multi-region: active-active for reads, single-writer per account region with failover (التحويل التلقائي إلى نظام احتياطي عند العطل); reconcile on recovery.

Observability (قابلية المراقبة عبر السجلات والمقاييس والتتبع)
- Trace id propagated (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط) (module13 ScopedValue), metrics per outcome (approved/declined/failed), alerts on reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك) drift and outbox lag.

Questions to ask back
- Which consistency is required between the customer debit and the merchant credit?
- Expected TPS and p99 (المئين 99: زمن أبطأ 1٪ من الطلبات) latency (زمن الاستجابة) budget? Peak multipliers (Black Friday)?
- Regulatory constraints on data residency and audit (التدقيق) retention?
