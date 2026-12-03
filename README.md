# Java-Examples - module-by-module Java deep dive for senior/staff fintech interviews

A Maven multi-module repository (`com.javaexamples:java-examples-parent:1.0.0`) where every example lives in a payments domain:
payments, wallets, accounts, ledgers (دفتر الأستاذ: السجل المحاسبي للقيود), FX, fees, fraud (الاحتيال), idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) and rate limiting (تحديد المعدل: حد لعدد الطلبات في فترة). Each module is standalone (no parent link),
has JUnit tests for contracts (عقد: ما تضمنه الدالة للمستدعي), invariants (ثابت يجب أن يبقى صحيحاً دائماً), error paths and concurrency, and a study guide in `docs/`.

Toolchain: JDK 21, Maven 3.9+, UTF-8. Test libraries only (JUnit Jupiter 5.10.x; AssertJ 3.24.2 in module16/17). Main code is JDK-only.
Versions deliberately vary between modules to mirror a real estate of services; do not normalise them.

**Java 17 vs 20 vs 21.** Modules target Java 17 or Java 21 (see the table). There is no Java 20 build: Java 20 was a short-lived
release in which virtual threads (خيوط افتراضية خفيفة تديرها JVM), record patterns (نمط السجل: فحص النوع وتفكيك الحقول معاً) and switch patterns were *previews*; they became final in 21. Every module doc has a
"Java version notes" table that labels each feature as Java 17, Java 21 (final), or preview, and shows the Java 19/20 status where relevant.

```bash
mvn clean test                # everything
mvn -pl module04 test         # one module (from the root)
```

## Module index
| Module | Artifact | Java | Topic | Highlights |
|---|---|---|---|---|
| [module01](module01/docs/module01.md) | module01-oop-clean-design | 21 (preview) | OOP, SOLID | bad/good per principle, Wallet, fee strategies with PREMIUM discount |
| [module02](module02/docs/module02.md) | module02-equals-hashcode-immutability | 17 | equals/hashCode, immutability (غير قابل للتغيير بعد الإنشاء) | mutable-key trap, Money/Email/CustomerId, PaymentLedger HashMap bug, ConfigHolder |
| [module03](module03/docs/module03.md) | module03-collections-hashmap | 17 | Collections | HashMap internals + treeify (تحويل سلسلة الدلو إلى شجرة), FxPairMap, frequency analyzer, LRU v1/v2/v3, ledger |
| [module04](module04/docs/module04.md) | module04-concurrent-collections | 21 | Concurrent collections | CHM atomic ops, idempotency cache, queues, COW, lost updates (تحديث مفقود: كتابة خيطٍ تمحو كتابة خيطٍ آخر), SlidingWindowRateLimiter |
| [module05](module05/docs/module05.md) | module05-generics | 17 | Generics (الأنواع العامة) | bounds, PECS (المنتج extends والمستهلك super), erasure (محو الأنواع: معاملات النوع تختفي وقت التشغيل), `Repository<T,ID>`, `Result<T,E>` |
| [module06](module06/docs/module06.md) | module06-streams-functional-programming | 17 | Streams | collectors, laziness, parallel pitfalls, RiskReport, AccountSummary, FxConversionResult |
| [module07](module07/docs/module07.md) | module07-modern-java-17 | 17 props / 21 compiler | Modern Java | records, sealed PaymentResult, switch patterns, text blocks, Java 8 vs 17 |
| [module08](module08/docs/module08.md) | module08-exceptions-error-handling | 21 | Exceptions | hierarchy, wrapping, try-with-resources, CircuitBreaker, PaymentErrorResponse |
| [module09](module09/docs/module09.md) | module09-concurrency-fundamentals | 17 | Concurrency basics | threads, synchronized/volatile/atomics, executors, latch/barrier/semaphore, producer-consumer (نمط المنتج والمستهلك عبر طابور) |
| [module10](module10/docs/module10.md) | module10-java-memory-model-volatile-atomic | 21 | JMM | happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر), CAS and ABA, atomics, heap (الكومة) vs stack |
| [module11](module11/docs/module11.md) | module11-locks-deadlocks-thread-pools | 17 | Locks and pools | ReentrantLock/RW/Stamped, deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر) + fixes, livelock (انشغال بلا تقدّم: خيوط تتراجع لبعضها باستمرار), ThreadPoolExecutor sizing |
| [module12](module12/docs/module12.md) | module12-completablefuture-async | 21 | CompletableFuture | composition (التركيب: بناء الكائن من كائنات أخرى), errors, timeouts (مهلة زمنية قصوى), PriceService, OrderFulfilment, PaymentWorkflow |
| [module13](module13/docs/module13.md) | module13-java21-modern-concurrency | 21 (preview) | Java 21 concurrency | virtual threads, structured concurrency (تزامن مُهيكل: المهام الفرعية تعيش داخل نطاق أبيها), ScopedValue, pinning (تثبيت الخيط الافتراضي على خيطه الحامل فلا يُحرَّر) |
| [module14](module14/docs/module14.md) | module14-jvm-internals-performance | 21 | JVM internals | class loading, JIT (المترجم الفوري أثناء التشغيل), string pool, GC pressure (ضغط على جامع القمامة بسبب كثرة التخصيص), boxing (تغليف القيم الأولية في كائنات وفكها), false sharing (مشاركة زائفة: متغيرات مستقلة في سطر الذاكرة المؤقتة نفسه), contention (تنافس الخيوط على المورد نفسه) |
| [module15](module15/docs/module15.md) | module15-senior-backend-coding-problems | 17 | Coding problems | P01-P15: counter, balance, transfer, state machine, idempotency, dedup (إزالة التكرار), limiter, LRU, ... |
| [module16](module16/docs/module16.md) | module16-revolut-interview-prep | 17 + AssertJ | Revolut live coding | `com.revolut.interview.{p01_bank,p02_bankTransfer,p03_payment,p04_ratelimiter}`, guides 01-08 |
| [module17](module17/docs/README.md) | module17-revolut-build-it | 17 + AssertJ | Revolut Build It | `com.revolut.buildit.*`: load balancer (موازنة الحمل بين عدة خوادم), cart, transfer, subscription, FX, shortener, limiter, ledger |
| [module18](module18/docs/module18.md) | module18-effective-java | 21 (17 + labelled 21 features) | Effective Java 3rd ed. | all 90 items: one class + one test per item, chapter docs, Java 17/21 updates |
| [explanations](explanations/docs/explanations.md) | explanations-sealed-pattern-matching | 21 | Sealed + patterns | Success/Failure/Pending, every pattern-matching form |

Cross-cutting documents: [STUDY_ROADMAP.md](STUDY_ROADMAP.md), [OVERALL_CHEATSHEET.md](OVERALL_CHEATSHEET.md), [REVOLUT_BUILD_IT_PROBLEMS.md](REVOLUT_BUILD_IT_PROBLEMS.md), [MISCONCEPTIONS.md](MISCONCEPTIONS.md), [THREAD_SAFETY.md](THREAD_SAFETY.md).

## Study order and package numbering
Packages inside every module are numbered in **dependency order** (`pNN_<topic>`, e.g. `module09.p05_executors`), so the file
tree reads top to bottom as a study path: foundations first, dependent capabilities next, advanced/integration topics, then
practice. A package only depends (by import or by concept) on lower-numbered packages; there are no cycles. module18 keeps its
Effective Java chapter prefix `chNN`.

- [STUDY_ROADMAP.md](STUDY_ROADMAP.md): convention, cycle analysis, recommended module order and milestones.
- `moduleNN/docs/study_order.md`: per package, what it introduces, what it depends on, what uses it, stage checkpoints.
- `tools/curriculum.py` is the source of truth. `python3 tools/package_order.py check` verifies coverage, numbering,
  backward-only prerequisites and no cycles; `python3 tools/package_order.py docs` regenerates the study maps.

## Arabic glosses
Advanced and medium-difficulty technical and financial terms (about 340, e.g. back-valued posting (قيد مُرحَّل بتاريخ قيمة سابق، يعيد احتساب كل الأرصدة بعده), fee waiver (إعفاء من الرسوم عند تحقق شرط مثل حد أدنى للرصيد),
quiet days (أيام بلا حركة على الحساب، يُرحَّل فيها رصيد اليوم السابق), netting, idempotency, throughput (الإنتاجية: عدد العمليات في وحدة الزمن), trade-off) carry a short Arabic explanation in parentheses right where they first
appear in each file, e.g. "happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر)". Glosses appear only in
prose: Java comments and Markdown text, never in code, `{@code}`, code blocks or headings. The terms live in
`tools/arabic_glossary.py`; after writing new docs, run `python3 tools/arabic_glossary.py apply` (re-running is safe),
or `... check` to list files with missing glosses.

## Misconceptions and pitfalls
Every module ends with a **misconceptions package** (`pNN_misconceptions`; `module18.misconceptions`; module04 has `p11_misconceptions` before practice). One class per misconception, each with a `Bad…` and a `Good…` version, and a `MisconceptionsTest` that shows the BAD version failing (races forced deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) with barrier hooks). `docs/misconceptions.md` in each module covers the intuition, why it fails, a simple example, the fix and design rule, "hard topics made simple" and a module takeaway. [MISCONCEPTIONS.md](MISCONCEPTIONS.md) is the cross-module index and lists the patterns that repeat across modules.

## What every module doc contains
Each module has a generated `docs/study_order.md` (numbered packages, prerequisites, checkpoints). Each `docs/moduleNN.md` starts with **Overview, Learning objectives, Prerequisites, Java version notes**, keeps the original
BAD/GOOD, cheat sheet and Q&A sections, and ends with a **Production deep dive**. Every module also ends with **two practice exercises** (scenario, requirements, hints, acceptance tests, stretch goal) with reference solutions in the module's last package, `pNN_practice` (`explanations.p01_sealed` for the explanations module; `module18.practice`) and one `PracticeTest` per module. The deep dive covers why each example matters in a bank or fintech, expected behaviour,
edge cases (حالة حدّية نادرة) and failure scenarios, trade-offs (مفاضلة بين مزايا وعيوب), Mermaid diagrams, **in-memory vs production guarantees**, common pitfalls and a checklist.

| Module | Production-grade additions |
|---|---|
| 01 | `p08_ddd` maker-checker (مُنشئ ومُراجع: موافقة شخصين مختلفين) approval aggregate (separation of duties (فصل المهام بين الأشخاص), domain events (حدث مجال: شيء مهم حدث في العمل)); `p09_hexagonal` transfer use case (ports, optimistic locking (قفل متفائل: التحقق من رقم الإصدار عند الحفظ), idempotency) |
| 02 | `p07_sensitive.CardNumber` (Luhn (خوارزمية لون للتحقق من صحة رقم البطاقة), PCI-safe `toString`); `p06_defensive.SignedSettlementBatch` (arrays in records); `p08_allocation.MoneyAllocator` (no lost cents) |
| 03 | `p08_reconciliation.StatementReconciler` (O(n+m) breaks report); `p07_history.BalanceHistory` (as-of balances, back-valuation (قيد بتاريخ قيمة سابق يغيّر الأرصدة اللاحقة)) |
| 04 | `p09_delay.PaymentRetryScheduler` (`DelayQueue`); `p10_ledger.InMemoryDoubleEntryLedger` (ordered locks, consistent snapshots (لقطة متسقة للحالة في لحظة واحدة)); `p07_cache.FxRateCache` (stampede-proof memoizer (حفظ نتيجة الحساب لإعادة استخدامها)) |
| 05 | `p08_currency.Amount<C>`/`FxRate<F,T>` (currency in the type); `p09_events.TypedEventBus` (type tokens (تمرير كائن Class لاسترجاع النوع وقت التشغيل), PECS, failure isolation) |
| 06 | `p06_settlement.NettingEngine` (multilateral netting (المقاصّة: حساب صافي المبالغ بين الأطراف)); `p07_aml.StructuringDetector` (AML (مكافحة غسل الأموال) rule) |
| 07 | `p08_lifecycle` sealed transaction state machine (Java 21 vs Java 17, proven equivalent); `p07_messages.CreditTransferMessage` (text blocks + XML injection) |
| 08 | `p04_validation` accumulating validator; `p07_redaction.LogSanitizer`; `p08_ambiguity.AmbiguousOutcomeHandler` (timeout is not failure) |
| 09 | `p06_scheduling.ResilientScheduler` (silent death of periodic tasks); `p07_context` propagation (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط) and leak prevention |
| 10 | `p06_snapshot.QuoteBook` vs `TornQuote` (multi-field consistency); `p07_lockfree.CreditLimitReserver` (`VarHandle` CAS) |
| 11 | `p02_conditions.FundingAwaitAccount` (`Condition` with deadlines (موعد نهائي مطلق لإنهاء العملية)); `p05_diagnostics.DeadlockDetector` (`ThreadMXBean`) |
| 12 | `p05_retry.AsyncRetry` (backoff + full jitter (عشوائية في التأخير لمنع تزامن المحاولات) + deadline); `p06_bulkhead.AsyncBulkhead` |
| 13 | `p03_throttling.BoundedVirtualFanOut` (virtual threads + semaphore admission control) |
| 14 | `p08_money.MinorUnitFees` (long vs BigDecimal, property-tested); `p01_benchmark.MiniBenchmark`; `p05_allocation.AllocationProbe` |
| 15 | `P16TransactionalOutbox` (at-least-once (مرة واحدة على الأقل، وقد يتكرر) + idempotent consumer); `P17PerKeyOrderedExecutor` |
| 16 | randomized transfer stress test, payment race tests, `docs/09_production_hardening.md`, deeper dives in guides 02-05/07 |
| 17 | `Ledger.reverse` (immutable corrections), deeper dives in every approach note |
| explanations | `OutcomeResponder` (outcome -> API response + action; fraud never revealed) |

## Conventions
- Money is `BigDecimal` with explicit scale; `double` appears only in deliberately "bad" examples.
- IDs are record value objects (كائن قيمة: يُعرَّف بقيمته لا بهويته); inputs are validated at construction.
- `bad/` packages compile and demonstrate the flaw; `good/` fixes it. Alternative solutions are kept side by side (`X`, `X2`, `v2`).
- Concurrency tests use latches and exact totals, never long sleeps. Clocks are injected.
- No secrets, no unsafe deserialisation (إلغاء التسلسل: إعادة بناء الكائن من البايتات), no frameworks.

## Suggested study order
01 -> 02 -> 03 -> 05 -> 06 -> 07 -> explanations -> 08 -> 09 -> 10 -> 04 -> 11 -> 12 -> 13 -> 14 -> 15 -> 16 -> 17 -> 18.
