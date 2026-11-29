# Module 17 - Revolut "Build It" problems

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Eight small systems in `com.revolut.buildit.*`, each with an approach note in this folder and AssertJ tests proving contracts (عقد: ما تضمنه الدالة للمستدعي), error paths and concurrency.

| # | System | Package | Approach |
|---|---|---|---|
| 1 | Load balancer (موازنة الحمل بين عدة خوادم) | `p07_loadbalancer` | [approach_01_loadbalancer.md](approach_01_loadbalancer.md) |
| 2 | Shopping cart | `p04_shoppingcart` | [approach_02_shoppingcart.md](approach_02_shoppingcart.md) |
| 3 | Money transfer | `p02_moneytransfer` | [approach_03_moneytransfer.md](approach_03_moneytransfer.md) |
| 4 | Subscription service | `p05_subscription` | [approach_04_subscription.md](approach_04_subscription.md) |
| 5 | Currency exchange | `p03_currencyexchange` | [approach_05_currencyexchange.md](approach_05_currencyexchange.md) |
| 6 | URL shortener | `p08_urlshortener` | [approach_06_urlshortener.md](approach_06_urlshortener.md) |
| 7 | Tiered rate limiter (تحديد المعدل: حد لعدد الطلبات في فترة) | `p06_ratelimiter` | [approach_07_ratelimiter.md](approach_07_ratelimiter.md) |
| 8 | Double-entry (القيد المزدوج: كل مدين يقابله دائن بالمبلغ نفسه) ledger (دفتر الأستاذ: السجل المحاسبي للقيود) | `p01_ledger` | [approach_08_ledger.md](approach_08_ledger.md) |

Each approach note ends with a **Deeper dive** (edge cases (حالة حدّية نادرة), failure scenarios, production notes). The ledger now includes immutable (غير قابل للتغيير بعد الإنشاء) reversals (عكس القيد بقيد مقابل بدلاً من حذفه) (`Ledger.reverse`).

How to use: read the approach, close it, implement from the requirements in 45 minutes, then diff against the reference. Run `mvn -pl module17 test` from the repo root.
