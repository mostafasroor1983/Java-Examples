# Module 06: stream misconceptions

Code: `module06.p12_misconceptions`. Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `peek` runs for every element | `count()` skips it, so the audit (التدقيق) is empty | Side effects (أثر جانبي: تغيير حالة خارج الدالة) in `forEach`/loops |
| 2 | `toMap` keeps the last value | `IllegalStateException: Duplicate key` | Always pass a merge function |
| 3 | A stream can be traversed twice | `IllegalStateException` | Keep the source; `Supplier<Stream>` |
| 4 | `toList()` = `collect(toList())` | Unmodifiable, so `sort`/`add` throw | `toCollection(ArrayList::new)` when mutating |
| 5 | `orElse(f())` calls `f` only when empty | `f` runs every time | `orElseGet(() -> f())` |
| 6 | `filter`/`map` run when written | Nothing runs without a terminal op | Finish the pipeline; return results |

---

## 1. "peek runs for every element"

**Why the intuition fails.** A stream does the least work its result needs. Since Java 9, `count()` on a
stream with a known size (a `List` source with no `filter`/`flatMap`) returns the size *without* traversing,
so `peek` never runs. Short-circuiting (إيقاف مبكر عند معرفة النتيجة) ops (`findFirst`, `anyMatch`, `limit`) also stop early.

```java
long n = ids.stream().peek(audit::add).count();   // n == 3, audit is empty
```

**Fix.** Side effects that matter go in a loop or `forEach`. Use `peek` only for debugging.
Code: `M01PeekForLogic`.

## 2. "Collectors.toMap keeps the last value, like Map.put"

**Why the intuition fails.** `toMap(k, v)` throws on the first duplicate key. Tests with unique data pass,
and production data with two payments from one merchant (التاجر) crashes.

```java
toMap(Payment::merchant, Payment::amount, BigDecimal::add, TreeMap::new)   // sum, sorted
```

Use `groupingBy` if you want *all* values per key. Code: `M02ToMapDuplicates`.

## 3. "A stream can be reused"

**Why the intuition fails.** A stream is a one-shot computation, not a container. The second terminal
operation throws `IllegalStateException`.

**Fix.** Keep the `List` and call `.stream()` again, or pass `Supplier<Stream<T>>`. Don't store streams
in fields. Code: `M03StreamReuse`.

## 4. "stream.toList() is the same as collect(Collectors.toList())"

| Call | Mutable (قابل للتغيير بعد الإنشاء)? | Nulls |
|---|---|---|
| `stream.toList()` (16+) | **no** | allowed |
| `collect(Collectors.toList())` | not specified (in practice `ArrayList`) | allowed |
| `collect(Collectors.toUnmodifiableList())` | no | **NPE** |
| `collect(Collectors.toCollection(ArrayList::new))` | **yes, guaranteed** | allowed |

Code: `M04ToListIsImmutable`.

## 5. "orElse(fallback()) is lazy"

**Why the intuition fails.** Java evaluates method arguments *before* the call. `orElse(remoteRate(pair))`
calls the remote service even when the cache had the rate.

**Fix.** `orElseGet(() -> remoteRate(pair))`. The same trap applies to `Map.getOrDefault(k, expensive())`
and `Objects.requireNonNullElse(x, expensive())`. Code: `M05OrElseIsEager`.

## 6. "The stream runs when I write filter/map"

**Why the intuition fails.** Intermediate operations (عملية وسيطة كسولة في Stream) only build a recipe. Returning a `Stream` from a
"validate" method means validation happens later, or never.

**Fix.** Run the terminal operation (عملية طرفية تشغّل الـStream) where the work must happen and return a `List`, `Map` or summary.
Code: `M06LazyWithoutTerminal`.

---

## Hard topics, made simple

- **How a pipeline really runs.** Elements go through the whole chain *one at a time* (`filter` → `map`
  → `collect` for element 1, then element 2, and so on). Stateful (يحتفظ بحالة بين الاستدعاءات) operations (`sorted`, `distinct`) are
  barriers that must see all elements first.
- **When parallel streams help.** They need large data (≥ ~10k elements of real work), a source that splits
  well (`ArrayList`, arrays, `IntStream.range`, not `LinkedList` or `iterate`), no shared mutable state,
  and no blocking I/O. They run on the common `ForkJoinPool` that the whole JVM shares.
- **Associativity.** `reduce(identity, op)` in parallel requires `op` to be associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) and `identity` to
  be a true identity. `reduce(10, Integer::sum)` adds 10 once per chunk.

## Module takeaway

A stream is a **lazy, one-shot description** of a computation. Make side effects explicit, decide what
happens to duplicate keys, and ask for exactly the result type you need.
