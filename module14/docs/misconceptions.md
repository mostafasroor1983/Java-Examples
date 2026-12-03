# Module 14: JVM, numeric and performance misconceptions

Code: `module14.p12_misconceptions`. Proof: `MisconceptionsTest`. Misconceptions 7–9 are about measurement
and the GC, so they are explained here; `p01_benchmark` has the JMH setup.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `==` on `Long` compares numbers | `1000L == 1000L` (boxed) is false | `equals` / unbox |
| 2 | `double` is fine for money | `0.1 × 10 ≠ 1.0` | `BigDecimal` from String / long cents |
| 3 | `map.get(42)` finds key `42L` | `null` | Same key type; typed ids |
| 4 | `Math.abs` is never negative | `abs(MIN_VALUE) < 0`, so a negative shard index | `Math.floorMod` |
| 5 | Overflow (تجاوز السعة الرقمية) throws | Wraps silently to negative | `long`, `addExact` |
| 6 | `+=` on strings in a loop is optimised | O(n²) copying | `StringBuilder` / `joining` |
| 7 | A `System.nanoTime` loop measures speed | Dead-code elimination (حذف الشيفرة التي لا تؤثر في النتيجة), no warm-up (الإحماء: تشغيل أولي حتى يُحسِّن JIT الشيفرة) | JMH |
| 8 | `System.gc()`/`finalize` free resources | Hints and deprecated hooks | try-with-resources, `Cleaner` |
| 9 | More heap (الكومة) = fewer problems | Longer pauses, hidden leaks | Size from GC logs |

---

## 1. "== on Integer/Long compares numbers"

**Why the intuition fails.** Boxed values from −128 to 127 come from a cache, so unit tests with small
numbers pass. Real amounts are separate objects, so `==` is false. Code: `M01BoxedEquality`.

## 2. "double is fine for money if I round at the end"

**Why the intuition fails.** Binary floating point can't represent 0.1 exactly.

```java
0.1 + 0.1 + ... (10 times)       // 0.9999999999999999
new BigDecimal(0.1)              // 0.1000000000000000055511151231257827021181583404541015625
BigDecimal.valueOf(0.1)          // 0.1 (uses Double.toString)
new BigDecimal("0.10")           // 0.10 (exact, keeps the scale)
```

Code: `M02DoubleForMoney`.

## 3. "map.get(42) finds the entry stored under 42L"

**Why the intuition fails.** `get(Object)` boxes `42` to `Integer`, and `Integer.equals(Long)` is false.
No compile error, no exception, just `null`.

**Fix.** Use the exact key type, or a `record AccountId(long value)` key so the mistake doesn't compile.
Code: `M03MixedBoxedKeys`.

## 4. "Math.abs never returns a negative number"

**Why the intuition fails.** `|Integer.MIN_VALUE|` = 2,147,483,648, which is larger than `Integer.MAX_VALUE`,
so `abs` overflows back to `MIN_VALUE`. One key in about four billion breaks sharding (تقسيم البيانات على عدة خوادم).

**Fix.** `Math.floorMod(hash, n)` always returns a value in `[0, n)`. Code: `M04AbsCanBeNegative`.

## 5. "Integer overflow throws"

**Why the intuition fails.** `int`/`long` arithmetic wraps silently. In money code the total becomes
negative and every `total < limit` check passes.

**Fix.** Use `long` minor units (أصغر وحدة للعملة مثل السنت), `Math.addExact`/`multiplyExact`/`toIntExact`. Code: `M05SilentOverflow`.

## 6. "String += in a loop is optimised"

**Why the intuition fails.** The compiler optimises one expression. A loop creates a new `String` each
iteration and copies all previous characters: about n²/2 copies. Code: `M06StringConcatInLoop`.

## 7. "A nanoTime loop tells me which version is faster" (explained)

**Why the intuition fails.**
- **No warm-up:** the first iterations run in the interpreter, and JIT (المترجم الفوري أثناء التشغيل) compilation happens part-way through.
- **Dead-code elimination:** if the result isn't used, the JIT removes the computation entirely.
- **Constant folding and loop unrolling** make the measured loop unlike real code.
- **GC and CPU frequency scaling** add noise.

**Fix.** JMH: `@Benchmark` methods return the result or sink it into a `Blackhole`. Use `@Warmup`,
`@Fork`, and look at the error bars (`p01_benchmark`).

## 8. "System.gc() and finalize() free resources" (explained)

`System.gc()` is a hint the JVM may ignore (and `-XX:+DisableExplicitGC` turns it off).
`finalize()` is deprecated for removal: it runs late or never, and it slows down GC. File handles,
sockets and DB connections must be closed **deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل)** with try-with-resources.
`java.lang.ref.Cleaner` is only a safety net.

## 9. "A bigger heap fixes memory problems" (explained)

A leak (an ever-growing cache, a listener list, a ThreadLocal in a pool) fills any heap eventually; a bigger
heap only delays the `OutOfMemoryError` and makes heap dumps larger. With some collectors, bigger heaps also mean
longer pauses. **Fix:** read GC logs (`-Xlog:gc*`), take a heap dump on OOM
(`-XX:+HeapDumpOnOutOfMemoryError`), look for the dominator in Eclipse MAT, and bound every cache.

---

## Hard topics, made simple

- **Escape analysis (تحليل الهروب: إزالة التخصيص إن لم يخرج الكائن من الدالة).** If the JIT can prove an object never leaves a method, it may never allocate it at
  all (scalar replacement). That's why small short-lived objects are cheap, *until* they escape into a
  collection or field.
- **Generational hypothesis.** Most objects die young. Young-generation collections are cheap and
  frequent. The expensive work is old-generation collection, so avoid promoting short-lived data into
  long-lived structures.
- **Contention (تنافس الخيوط على المورد نفسه) vs allocation.** In concurrent code, cache-line contention (false sharing (مشاركة زائفة: متغيرات مستقلة في سطر الذاكرة المؤقتة نفسه), a hot
  `AtomicLong`) often costs more than allocation. `LongAdder` and padding (`p10_falsesharing`) address it.

## Module takeaway

Know your **number types** (boxing (تغليف القيم الأولية في كائنات وفكها), decimal, overflow) and **measure before optimising**. Use JMH for
code and GC logs and heap dumps for memory. Most "performance" bugs are correctness bugs that only show
up at scale.
