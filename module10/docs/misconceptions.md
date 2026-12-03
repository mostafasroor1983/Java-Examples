# Module 10: memory model and lock-free misconceptions

Code: `module10.p09_misconceptions`. Proof: `MisconceptionsTest`. Every test is deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل): hooks
run "the other thread's" action at the exact moment that breaks the BAD version.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | CAS compares values | `AtomicReference<Long>` CAS with 1000L fails | CAS is `==`; use `AtomicLong` |
| 2 | Atomic class ⇒ atomic update | `set(get() + x)` loses deposits | One call: `addAndGet`/`updateAndGet` |
| 3 | Two atomics stay consistent | A reader sees 1,900 out of 2,000 | One immutable (غير قابل للتغيير بعد الإنشاء) state, one CAS |
| 4 | `updateAndGet`'s function runs once | Two SMS for one withdrawal | Pure functions; side effects (أثر جانبي: تغيير حالة خارج الدالة) after |
| 5 | CAS success = nothing changed | ABA puts a popped node back | Version with `AtomicStampedReference` |
| 6 | Without races in tests, the code is fine | JIT/CPU reordering breaks unsafe publication (نشر غير آمن: قد يُرى الكائن نصف مبني) | Happens-before (علاقة يحدث-قبل: تضمن أن يرى خيطٌ ما كتبه خيطٌ آخر), not "it worked" |

---

## 1. "compareAndSet compares values"

**Why the intuition fails.** CAS is a CPU instruction on a memory word, so for references it compares
addresses. `Long` objects outside −128..127 are new objects each time they are boxed.

```java
AtomicReference<Long> v = new AtomicReference<>(1000L);
v.compareAndSet(1000L, 1001L);   // false: two different Long objects
```

**Fix.** Use `AtomicLong`/`AtomicInteger` for numbers. For objects, pass the exact reference you got from
`get()`. Code: `M01CasComparesValues`.

## 2. "Using an Atomic class makes my update atomic"

**Why the intuition fails.** Atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ) applies to *one method call*. `balance.set(balance.get() + x)` is
two calls with a gap between them.

**Fix.** `addAndGet`, `updateAndGet(f)`, `accumulateAndGet(x, f)`, or a CAS loop. Code: `M02GetThenSet`.

## 3. "Two atomic variables updated in sequence stay consistent"

**Why the intuition fails.** A reader can run between the debit (قيد خصم من الحساب) and the credit. The total is wrong at
that moment, and a risk check or report reading it acts on wrong data.

**Fix.** Make the whole state an immutable record and swap it atomically:

```java
AtomicReference<Balances> state = ...;
state.updateAndGet(s -> new Balances(s.a() - amt, s.b() + amt));   // readers see before OR after
```

Code: `M03TwoAtomicsAreNotOne`.

## 4. "The update function runs once"

**Why the intuition fails.** `updateAndGet` is a loop: *read → f(read) → CAS*. If the CAS fails, it runs
`f` again. A side effect in `f` happens once per attempt.

**Fix.** Keep `f` pure. Do the side effect *after* `updateAndGet`, using its return value. The same applies
to `ConcurrentHashMap.compute` (which may be retried (إعادة المحاولة) internally) and to any optimistic-locking retry.
Code: `M04SideEffectsInUpdate`.

## 5. "If CAS succeeds, nothing changed since I read"

**Why the intuition fails (ABA).** The value can go A → B → A. CAS sees A and succeeds, but the
structure around A has changed (in the example, a popped node comes back).

**Fix.** Add a version counter: `AtomicStampedReference` (reference + int stamp), or use immutable nodes
that are never reused. The JVM's GC already prevents most memory-reuse ABA, but *logical* reuse
(pushing the same object again) still causes it. Code: `M05AbaProblem`.

## 6. "If it never failed in my tests, the publication is safe" (explained, not coded)

**Why the intuition fails.** Without a *happens-before* edge, the JIT (المترجم الفوري أثناء التشغيل) and CPU may reorder writes. Another
thread can see a non-null reference to an object whose fields are still default values. This almost never
shows up on x86 laptops (strong memory model), but it does on ARM servers (weaker memory model, e.g.
AWS Graviton and Apple silicon).

**Fix.** Publish through something that creates happens-before: a `volatile` field, `final` fields set in
the constructor (when `this` doesn't escape), a concurrent collection, `synchronized`, or `Thread.start/join`.
Double-checked locking **requires** `volatile`. See `p02_happensbefore` and `p03_jmm`.

---

## Hard topics, made simple

- **Happens-before in one sentence:** *if A happens-before B, then B sees everything A wrote.* The edges you
  use every day are: unlock → later lock of the same monitor, volatile write → later volatile read,
  `start()` → the new thread's actions, and thread actions → `join()` returning.
- **Lock-free (خالٍ من الأقفال: يتقدم خيط واحد على الأقل دائماً) ≠ wait-free (خالٍ من الانتظار: كل خيط ينهي في عدد محدود من الخطوات) ≠ fast.** Lock-free means *some* thread always makes progress. Under heavy
  contention (تنافس الخيوط على المورد نفسه) CAS loops can retry many times, and a lock (which parks waiting threads) can be cheaper. Measure.
- **`LongAdder` vs `AtomicLong`.** `LongAdder` spreads updates over several cells (no single hot spot (مفتاح ساخن يتلقى معظم الحمل)), so
  increments are faster, but `sum()` is not an atomic snapshot (لقطة متسقة للحالة في لحظة واحدة). Use it for metrics, not for limits.

## Module takeaway

Atomicity is per **operation**, visibility is per **happens-before edge**, and correctness is per
**invariant (ثابت يجب أن يبقى صحيحاً دائماً)**. Group related state into one immutable value, change it with one CAS, and keep the
CAS function pure.
