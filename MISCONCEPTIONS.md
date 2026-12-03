# Misconceptions across the curriculum

Every module has a **misconceptions package** with one class per misconception, each holding a `Bad…` and a
`Good…` version, and a `MisconceptionsTest` that shows the BAD version failing and the GOOD version holding.
Race conditions (حالة تسابق: النتيجة تعتمد على توقيت الخيوط) are forced deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) with barrier hooks, so the tests don't depend on luck.
Each module's `docs/misconceptions.md` explains:

1. **The intuition**: what most engineers assume.
2. **Why it fails**: the mechanism (JVM, library contract (عقد: ما تضمنه الدالة للمستدعي), or domain rule) that breaks it.
3. **A simple example**: a few lines that show the failure.
4. **The fix and design rule**: the smallest change that makes the problem impossible or visible.
5. **Hard topics, made simple**: two or three advanced ideas from the module, explained plainly.
6. **Module takeaway**: one sentence to remember.

**How to study a module's misconceptions:** read the intuition, predict what breaks, run the BAD test,
then cover the doc and explain the GOOD fix out loud. In an interview, naming the trap first counts for more
than fixing it.

| Module | Package | Doc | The misconceptions in one line | Takeaway |
|---|---|---|---|---|
| 01 OOP & SOLID | `module01.p13_misconceptions` | [doc](module01/docs/misconceptions.md) | setters ≠ encapsulation (التغليف: إخفاء الحالة الداخلية خلف الدوال), leaky getters, fragile base class, behavioural LSP, constructor virtual calls, hidden `now()` | Design around rules that must always hold |
| 02 equals/hashCode | `module02.p13_misconceptions` | [doc](module02/docs/misconceptions.md) | equals without hashCode, subclass symmetry, `BigDecimal` scale, `final` ≠ immutable (غير قابل للتغيير بعد الإنشاء), shallow records, array components | Decide what "same" means, freeze it, derive equality from it |
| 03 Collections | `module03.p13_misconceptions` | [doc](module03/docs/misconceptions.md) | remove while iterating, fixed-size lists, `remove(int)`, HashMap order, comparator = equality, PQ iteration | Rely only on what a collection promises |
| 04 Concurrent collections | `module04.p11_misconceptions` | [deep dive](module04/docs/misconceptions_deep_dive.md) | check-then-act on CHM, re-entrant `computeIfAbsent`, `size()` limits, weak iteration, nulls, COW misuse, unbounded queues, `take()` ≠ processed, mutable (قابل للتغيير بعد الإنشاء) values, `LongAdder` limits | One decision = one atomic operation |
| 05 Generics (الأنواع العامة) | `module05.p11_misconceptions` | [doc](module05/docs/misconceptions.md) | raw types, covariant (تغاير: النوع يتبع اتجاه الوراثة) arrays, unchecked casts, generic varargs (معاملات متغيرة العدد), PECS (المنتج extends والمستهلك super), erasure (محو الأنواع: معاملات النوع تختفي وقت التشغيل) | Keep the compiler in charge of types |
| 06 Streams | `module06.p12_misconceptions` | [doc](module06/docs/misconceptions.md) | `peek` skipped, `toMap` duplicates, reuse, immutable `toList`, eager (فوري: يُحسب مباشرة لا عند الحاجة) `orElse`, laziness | A stream is a lazy, one-shot description |
| 07 Modern Java | `module07.p10_misconceptions` | [doc](module07/docs/misconceptions.md) | unvalidated records, `default` on sealed switch, `switch(null)`, `var` + `<>`, text-block `\n`, fall-through | Don't turn off the compiler's new checks |
| 08 Exceptions | `module08.p10_misconceptions` | [doc](module08/docs/misconceptions.md) | catch-and-log, return in finally, lost cause, close masking, retry (إعادة المحاولة) everything, leaky messages | Every catch must leave a correct, visible state |
| 09 Concurrency basics | `module09.p09_misconceptions` | [doc](module09/docs/misconceptions.md) | volatile ≠ atomic, swallowed interrupts, `run()` vs `start()`, `submit` hides errors, `shutdown` doesn't wait, ThreadLocal leaks | Know which guarantee (atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ), visibility, ordering) each tool gives |
| 10 JMM & lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) | `module10.p09_misconceptions` | [doc](module10/docs/misconceptions.md) | CAS on boxed values, get-then-set, two atomics, impure update functions, ABA, unsafe publication (نشر غير آمن: قد يُرى الكائن نصف مبني) | One immutable state, one CAS, pure functions |
| 11 Locks & pools | `module11.p08_misconceptions` | [doc](module11/docs/misconceptions.md) | unlock without finally, RW upgrade, lock ordering, nested-submit starvation (تجويع: خيط لا يحصل على المورد أبداً), pool growth, shared monitors | Release always, order globally, bound pools |
| 12 CompletableFuture | `module12.p11_misconceptions` | [doc](module12/docs/misconceptions.md) | `thenApply` thread, wrapped exceptions, cancel doesn't stop work, `allOf` waits, common pool, `thenApply` vs `thenCompose` | Know the thread, the failure shape and what really stops |
| 13 Virtual threads (خيوط افتراضية خفيفة تديرها JVM) | `module13.p07_misconceptions` | [doc](module13/docs/misconceptions.md) | no natural limit, ThreadLocal caches, daemon threads, ScopedValue lifetime, "faster", pinning (تثبيت الخيط الافتراضي على خيطه الحامل فلا يُحرَّر) | Blocking gets cheap, work doesn't; limit downstream (الخدمة التالية التي نستدعيها) explicitly |
| 14 JVM performance | `module14.p12_misconceptions` | [doc](module14/docs/misconceptions.md) | boxed `==`, double money, mixed key types, `abs(MIN_VALUE)`, silent overflow (تجاوز السعة الرقمية), string `+=`, naive benchmarks, GC myths | Know your number types; measure before optimising |
| 15 Interview problems | `module15.p19_misconceptions` | [doc](module15/docs/misconceptions.md) | idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) payload (حمولة الطلب: البيانات المرسلة), LRU order, fixed-window (نافذة زمنية ثابتة تبدأ من جديد كل فترة) bursts, dual write, retry jitter (عشوائية في التأخير لمنع تزامن المحاولات), per-key ordering | Identity, time and order, enforced across retries and crashes |
| 16 Live-coding katas | `com.revolut.interview.p06_misconceptions` | [doc](module16/docs/misconceptions.md) | `divide` without scale, self-transfer, negative amounts, overwrite on open, null not-found | List edge cases (حالة حدّية نادرة) first; validate before mutating |
| 17 Build-it problems | `com.revolut.buildit.p10_misconceptions` | [doc](module17/docs/misconceptions.md) | hash codes as ids, round-robin (الدور الدائري: كل خادم بدوره) overflow, rounding each step, billing-date drift, unbalanced ledger (دفتر الأستاذ: السجل المحاسبي للقيود), token-bucket remainder | Name the invariant (ثابت يجب أن يبقى صحيحاً دائماً); show where it is enforced |
| 18 Effective Java | `module18.misconceptions` | [doc](module18/docs/misconceptions.md) | shallow clone, copy-then-validate, nested iterators, broken comparators, ordinals, Optional misuse | Prefer immutability and tested library building blocks |

## Patterns that repeat across modules

| Pattern | Where it shows up | The general fix |
|---|---|---|
| **Check-then-act** | CHM (04), volatile counter (09), get-then-set (10), self-transfer (16) | Make the decision and the change one atomic step |
| **Shared mutable state escaping** | getters (01), `final` lists and records (02), `clone` and `Date` (18) | Copy at the boundary or use immutable types |
| **A wrapper or default hides the real thing** | `default` on sealed switch (07), `CompletionException` (12), catch-and-log (08), `submit()` (09) | Unwrap, remove the catch-all, make the outcome explicit |
| **Works in small tests, fails at scale** | boxed `==` (14), HashMap order (03), overflow (14, 17), pool starvation (11) | Test edges: large values, MIN/MAX, many keys, full pools |
| **Two writes that should be one** | two atomics (10), dual write (15), unbalanced postings (ترحيل: قيد يُسجَّل على حساب في الدفتر) (17), debit (قيد خصم من الحساب) without credit (16) | One transaction / one immutable state / outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل) |
| **Hidden laziness or eagerness** | `peek`/laziness (06), `orElse` (06), `thenApply` thread (12) | Know when code actually runs |
| **No back-pressure** | unbounded queues (04, 11), virtual threads without limits (13), retries without jitter (15) | Bound every queue, limit every downstream, jitter every retry |
