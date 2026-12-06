# Module 06 - Streams and Functional Programming

> **Study order:** packages are numbered in dependency order (`pNN_<topic>`). See [study_order.md](study_order.md) for prerequisites, what each package introduces, and stage checkpoints.

Package root: `module06`. Domain: entry statements, risk reports, FX conversion batches.

## Overview
Streams are how most reporting, reconciliation (المطابقة: مقارنة سجلاتنا بكشف البنك), risk and statement code is written in modern Java. They are also a
common source of subtle money bugs: `double` sums, `toMap` collisions (تصادم: مفتاحان في الخانة نفسها), side effects (أثر جانبي: تغيير حالة خارج الدالة) that silently do not run,
and parallel streams sharing mutable (قابل للتغيير بعد الإنشاء) state. This module builds the mental model (lazy, vertical, single-use pipelines),
covers every important collector, and applies them to **multilateral netting (المقاصّة: حساب صافي المبالغ بين الأطراف) for settlement (التسوية: التحويل الفعلي للأموال بين الأطراف)** (`p06_settlement.NettingEngine`)
and an **AML (مكافحة غسل الأموال) structuring (تجزئة الإيداعات للتهرب من حد الإبلاغ) rule** (`p07_aml.StructuringDetector`).

## Learning objectives
- Predict execution order and laziness of a pipeline, and know which operations are stateful (يحتفظ بحالة بين الاستدعاءات) barriers.
- Use `groupingBy`/`partitioningBy`/`toMap`/`teeing`/`reducing` with correct downstream (الخدمة التالية التي نستدعيها) collectors and map factories.
- Aggregate `BigDecimal` exactly and deterministically (حتمي: النتيجة والترتيب نفسهما في كل تشغيل) (ordering matters for audit (التدقيق) reports).
- Decide when a parallel stream helps and when it is wrong (shared state, I/O, common pool contention (تنافس الخيوط على المورد نفسه)).
- Use `Optional` correctly (as a return type, never as a field, parameter or collection element).

## Prerequisites
- Lambdas and functional interfaces (واجهة بدالة مجردة واحدة تُستخدم مع lambda); module03 collections; module02 `BigDecimal` rules.

## Java version notes
| Feature | Status | Where |
|---|---|---|
| Streams, collectors, `Optional` | Java 8+ | everywhere |
| `Collectors.teeing` | Java 12 | `p02_collectors` |
| `Stream.toList()` (unmodifiable), `mapMulti` | Java 16 | `p07_aml`, tests |
| Records as grouping keys | **Java 17** | `p07_aml.StructuringDetector.AccountDay` |
| Gatherers (`Stream.gather`) | Java 22+ preview, **not** available in 17/20/21 | mention only |

## Mental model
A stream is a lazy pipeline: *source -> intermediate ops -> terminal op*. Elements flow **one at a time**
through all stages (vertical processing) until a stateful barrier (`sorted`, `distinct`) or the end.
Nothing runs without a terminal operation (عملية طرفية تشغّل الـStream), and a stream can be consumed once.

## Map of the module
| Package | Contents |
|---|---|
| `p01_basics` | `filter/map/flatMap/sorted/reduce/max/anyMatch`, `IntStream`, top-N by grouped volume |
| `p02_collectors` | `DownstreamCollectors` (joining/filtering/flatMapping/averaging per group); `groupingBy` (with downstream + map factory), `partitioningBy`, `toMap` with/without merge, `joining`, `teeing`, nested grouping, custom `summingBigDecimal` collector |
| `p03_lazy` | execution trace proving laziness, infinite `Stream.iterate` + `limit`, `sorted` barrier, single-use |
| `p05_parallel` | associativity requirement, shared-state bug, `collect` vs `forEach`, dedicated `ForkJoinPool` |
| `p04_pitfalls` | `double` for money, `toMap` NPE on null values, `Optional.get`, side effects elided by `count()` |
| `p08_exercise1` | `RiskReport` per account with flagging |
| `p09_exercise2` | `AccountSummary` monthly statement |
| `p10_exercise3` | `FxConversionResult` batch conversion with partial failure |
| `p13_maps` | List -> Map (`toMap` merge/factory, `groupingBy`, `partitioningBy`, flatMap to entries), Map -> List, Map -> Map (filter, invert, merge, sort by value) |

## BAD vs GOOD
```java
// BAD: throws IllegalStateException on the second entry for account A
txs.stream().collect(Collectors.toMap(Transaction::accountId, Transaction::amount));
// GOOD
txs.stream().collect(Collectors.toMap(Transaction::accountId, Transaction::amount, BigDecimal::add));
```
```java
// BAD: shared mutable state from parallel forEach -> lost elements / AIOOBE
List<Integer> out = new ArrayList<>(); range(0, n).parallel().forEach(out::add);
// GOOD
range(0, n).parallel().boxed().collect(toList());
```
```java
// BAD: 0.1 + 0.2 = 0.30000000000000004
amounts.stream().mapToDouble(Double::parseDouble).sum();
// GOOD
amounts.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
```
```java
// BAD: since Java 9, count() may skip map() entirely when the size is known
values.stream().map(v -> { counter++; return v; }).count();
```

## Parallel streams: when
Yes: large in-memory `ArrayList`/array/range, CPU-bound, stateless (عديم الحالة), associative (تجميعي: طريقة تجميع العمليات لا تغيّر النتيجة) reduction, no I/O, you measured.
No: small collections, I/O or blocking calls (starves the common pool), `LinkedList`/`Iterator` sources, order-dependent logic,
anything in a latency-sensitive request path shared with other code using the common pool.

## Key Takeaways
- Streams are lazy; `peek` for debugging only; side effects belong in `forEach`/`collect`.
- `reduce` needs an identity and an associative, stateless operation. `BigDecimal::add` is fine; `(a,b) -> a-b` is not.
- `toMap` throws on duplicate keys and NPEs on null values; always pass a merge function.
- `groupingBy` with a downstream collector replaces most manual map-building.
- `Collectors.teeing` does two aggregations in one pass.
- Use `Optional.orElseThrow(Supplier)` with a message, never bare `get()`.
- Loops are fine. Streams are for declarative transformations, not for everything.

## Cheat Sheet
Quick reminder, grouped by what you need to do. Static imports assumed: `Collectors.*`, `Comparator.*`, `Function.identity`, `BigDecimal.ZERO`.
Tags: **(9)**, **(10)**, **(11)**, **(12)**, **(16)**, **(21)** = the Java version that added it; everything else is Java 8. Map-specific idioms are in [Maps with streams](#maps-with-streams-list---map-map---list-map---map-p13_maps).

### Core (the ones you use every day)
| Need | Stream idiom |
|---|---|
| sum money | `.map(Tx::amount).reduce(ZERO, BigDecimal::add)` |
| group + sum | `groupingBy(key, reducing(ZERO, mapper, BigDecimal::add))` |
| group + count | `groupingBy(key, counting())` |
| two buckets (خانة في جدول التجزئة) | `partitioningBy(predicate)` |
| key -> value | `toMap(k, v, merge)` |
| top-N | `.sorted(cmp.reversed()).limit(n)` |
| first match | `.filter(p).findFirst()` |
| flatten | `.flatMap(List::stream)` |
| avoid boxing (تغليف القيم الأولية في كائنات وفكها) | `IntStream`/`LongStream`/`mapToInt` |
| CSV | `.collect(joining(",", "[", "]"))` |

### Creating streams
| Need | Idiom |
|---|---|
| from values / array | `Stream.of(a, b, c)`, `Arrays.stream(arr)`, `Arrays.stream(arr, from, to)` |
| several lists into one stream | `Stream.of(l1, l2, l3).flatMap(List::stream)`; for two streams: `Stream.concat(s1, s2)` |
| an index loop | `IntStream.range(0, n)` (excludes n), `IntStream.rangeClosed(1, n)` (includes n) |
| a sequence with a stop condition **(9)** | `Stream.iterate(start, d -> !d.isAfter(end), d -> d.plusDays(1))` |
| an infinite sequence | `Stream.iterate(1, x -> x * 2).limit(10)`, `Stream.generate(UUID::randomUUID).limit(n)` |
| 0 or 1 elements from a nullable **(9)** | `Stream.ofNullable(maybeNull)` |
| Optional -> stream **(9)** | `opt.stream()`; drop the empty ones: `.flatMap(Optional::stream)` |
| file lines (closes the file) | `try (Stream<String> lines = Files.lines(path)) { ... }` |
| split a string | `Pattern.compile(",").splitAsStream(csv)`, `"a\nb".lines()` **(11)** |
| characters | `s.chars()` gives an `IntStream`; `s.chars().mapToObj(c -> (char) c)` gives `Stream<Character>` |
| random numbers | `new Random(seed).ints(n, 0, 100)` (use a seed in tests) |
| a reusable "stream" | `Supplier<Stream<Tx>> src = txs::stream;` then `src.get()` each time |

### Filtering and slicing
| Need | Idiom |
|---|---|
| combine predicates | `filter(isDebit.and(isLarge).negate())`, `filter(Predicate.not(String::isBlank))` **(11)** |
| drop nulls | `.filter(Objects::nonNull)` |
| distinct (uses `equals`/`hashCode`) | `.distinct()` |
| distinct by key, keep the first | `toMap(Tx::id, identity(), (a, b) -> a, LinkedHashMap::new).values()` |
| skip a header / paginate | `.skip(1)`; page p: `.skip((long) p * size).limit(size)` |
| prefix of a **sorted** input **(9)** | `.takeWhile(t -> t.date().isBefore(cutoff))` stops at the first element that fails |
| skip a sorted prefix **(9)** | `.dropWhile(t -> t.amount().signum() < 0)` |
| type filter + cast | `.filter(Card.class::isInstance).map(Card.class::cast)` (or a pattern in `mapMulti`) |

### Mapping and flattening
| Need | Idiom |
|---|---|
| element -> field | `.map(Tx::accountId)` |
| list of lists -> list | `.flatMap(List::stream)` |
| one element -> 0..n elements **(16)** | `.<Leg>mapMulti((tx, sink) -> { sink.accept(debit(tx)); sink.accept(credit(tx)); })` |
| map and drop failures | `.map(this::tryParse).flatMap(Optional::stream)` **(9)** |
| element with its index | `IntStream.range(0, list.size()).mapToObj(i -> i + ":" + list.get(i))` |
| zip two lists | `IntStream.range(0, Math.min(a.size(), b.size())).mapToObj(i -> f(a.get(i), b.get(i)))` |
| neighbouring pairs (i-1, i) | `IntStream.range(1, list.size()).mapToObj(i -> pair(list.get(i - 1), list.get(i)))` |
| fixed-size chunks (batches) | `IntStream.range(0, (n + size - 1) / size).mapToObj(i -> list.subList(i * size, Math.min(n, (i + 1) * size)))` |
| cartesian product | `a.stream().flatMap(x -> b.stream().map(y -> pair(x, y)))` |
| to an array | `.toArray(String[]::new)`; ints: `.mapToInt(Integer::intValue).toArray()` |

### Sorting and comparators
| Need | Idiom |
|---|---|
| by a field, descending | `sorted(comparing(Tx::amount).reversed())` or `comparing(Tx::amount, reverseOrder())` |
| several fields | `comparing(Tx::accountId).thenComparing(Tx::date, reverseOrder()).thenComparing(Tx::id)` |
| primitive key (no boxing) | `comparingInt(String::length)`, `comparingLong(...)` |
| nullable field | `comparing(Tx::reference, nullsLast(naturalOrder()))` |
| case-insensitive | `sorted(String.CASE_INSENSITIVE_ORDER)` |
| deterministic ties | always end with a unique key: `.thenComparing(Tx::id)` |
| 2nd highest distinct value | `.distinct().sorted(reverseOrder()).skip(1).findFirst()` |
| min **and** max in one pass **(12)** | `teeing(minBy(cmp), maxBy(cmp), (min, max) -> ...)` |
| reverse a list (not a stream job) | `list.reversed()` **(21)** or `Collections.reverse(copy)` |

### Matching, finding, counting
| Need | Idiom |
|---|---|
| does any / all / none match | `anyMatch(p)`, `allMatch(p)`, `noneMatch(p)` (they short-circuit; `allMatch` on empty = `true`) |
| first / any element | `findFirst()` (respects order), `findAny()` (faster in parallel) |
| index of first match | `IntStream.range(0, l.size()).filter(i -> p.test(l.get(i))).findFirst()` returns `OptionalInt` |
| max / min by field | `max(comparing(Tx::amount))` returns `Optional<Tx>` |
| max BigDecimal | `.map(Tx::amount).max(naturalOrder())` or `.reduce(BigDecimal::max)` |
| are all elements unique? | `list.stream().distinct().count() == list.size()` |
| find duplicates | `groupingBy(identity(), counting())` then keep entries with `getValue() > 1` |
| most frequent element | `groupingBy(identity(), counting()).entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)` |
| count as `int`, not `Long` | `collectingAndThen(counting(), Long::intValue)` or `summingInt(x -> 1)` |

### Numbers and money
| Need | Idiom |
|---|---|
| int/long sum, avg, min, max | `mapToInt(f).sum()`, `.average()` (returns `OptionalDouble`), `.summaryStatistics()` (all in one pass) |
| sum with overflow detection | `mapToLong(f).reduce(0L, Math::addExact)` |
| sum `BigDecimal` | `reduce(ZERO, BigDecimal::add)` or `reducing(ZERO, mapper, BigDecimal::add)` |
| average `BigDecimal` **(12)** | `teeing(reducing(ZERO, f, BigDecimal::add), counting(), (s, c) -> c == 0 ? ZERO : s.divide(valueOf(c), 2, HALF_EVEN))` |
| debits / credits | `filter(t -> t.amount().signum() < 0)` (never `compareTo(...) == -1`) |
| statistics per group | `groupingBy(k, summarizingLong(Tx::cents))` gives count, sum, min, avg and max |
| reusable money collector | `Collector.of(() -> new BigDecimal[]{ZERO}, (a, t) -> a[0] = a[0].add(f(t)), (x, y) -> { x[0] = x[0].add(y[0]); return x; }, a -> a[0])` |

### Collecting to collections and strings
| Need | Idiom |
|---|---|
| a list you can change | `collect(toCollection(ArrayList::new))` (`toList()` **(16)** is unmodifiable) |
| read-only list / set / map **(10)** | `toUnmodifiableList()`, `toUnmodifiableSet()`, `toUnmodifiableMap(k, v)` |
| sorted set | `toCollection(TreeSet::new)`; with a comparator: `toCollection(() -> new TreeSet<>(cmp))` |
| post-process the result | `collectingAndThen(toList(), Collections::unmodifiableList)` |
| join strings | `joining()`, `joining(", ")`, `joining(", ", "[", "]")` |
| string with a header | `Stream.concat(Stream.of(header), rows.stream().map(Row::csv)).collect(joining("\n"))` |

### Advanced downstream collectors (inside `groupingBy` / `partitioningBy`)
Examples: `p02_collectors.DownstreamCollectors` (mapping+joining, filtering vs filter, flatMapping, averagingLong vs exact average), `p13_maps.ListToMap` (mapping+toList, maxBy, nested, ordered keys), `p11_practice.Exercise1MonthlyCashflow` (teeing per group).

| Need | Downstream |
|---|---|
| ids per group | `mapping(Tx::id, toList())` |
| ids per group as one string | `mapping(Tx::id, joining(","))` |
| only some elements, but keep empty groups **(9)** | `filtering(Tx::isDebit, toList())` (a `filter` before `groupingBy` would drop the whole key) |
| flatten each group **(9)** | `flatMapping(o -> o.lines().stream(), toList())` |
| max element per group | `collectingAndThen(maxBy(cmp), Optional::orElseThrow)` |
| two results per group **(12)** | `teeing(counting(), reducing(ZERO, f, BigDecimal::add), Summary::new)` |
| average per group | `averagingLong(Tx::cents)` (returns a `double`: for reports only, never for money) |
| nested group | `groupingBy(k2, TreeMap::new, counting())` |
| ordered keys | `groupingBy(k, TreeMap::new, downstream)` or `LinkedHashMap::new` |

### Optional (the result of `findFirst`, `max`, `min`, `reduce` without identity)
| Need | Idiom |
|---|---|
| default value (cheap) | `opt.orElse(ZERO)` |
| default value (expensive or with side effects) | `opt.orElseGet(() -> loadDefault())` (only called if empty) |
| fail with a message | `opt.orElseThrow(() -> new AccountNotFound(id))` |
| transform | `opt.map(Tx::amount)`; when the function returns an Optional: `opt.flatMap(this::findAccount)` |
| fallback Optional **(9)** | `opt.or(() -> cache.lookup(id))` |
| act on both cases **(9)** | `opt.ifPresentOrElse(this::send, this::logMissing)` |
| never | `opt.get()`, Optional as a field, parameter or collection element |

### Parallel and debugging
| Need | Idiom |
|---|---|
| parallel only when measured | `list.parallelStream()...collect(...)` (never `forEach` into a shared list) |
| a dedicated pool, not the common pool | `pool.submit(() -> list.parallelStream().map(f).toList()).get()` |
| keep order in parallel output | `forEachOrdered`, or `collect` (it preserves encounter order) |
| see what flows through | `.peek(t -> log.debug("after filter {}", t))` (debugging only; it may be skipped) |
| run a side effect per element | terminal `forEach`, or just a `for` loop |

### Use a loop instead when
- You need running state between elements (running balance, sliding window, retries).
- You need `break`/`continue` with complex conditions, or checked exceptions.
- The index matters in several places, or you mutate the source.
- Gatherers (`Stream.gather`, windowing and scan in the stream) need Java 22+ (preview) / 24 (final), so they are not available on 17/21.

## 10 Interview Q&A
1. **Intermediate vs terminal operations?** Intermediate return a stream and are lazy (`filter`, `map`, `sorted`); terminal trigger execution (`collect`, `reduce`, `forEach`, `count`).
2. **What is a stateful intermediate op?** One that needs to see all/previous elements: `sorted`, `distinct`, `limit`, `skip`. They break pure vertical processing.
3. **Why must `reduce`'s operator be associative?** Parallel execution splits the source and combines partial results in an arbitrary tree; non-associative ops give different answers.
4. **Which thread pool (مجموعة خيوط يُعاد استخدامها) do parallel streams use?** The common `ForkJoinPool` (parallelism = cores - 1). Blocking in it starves every other parallel stream in the JVM.
5. **How do you sum `BigDecimal` with a collector?** There is no `summingBigDecimal`; use `reducing(ZERO, mapper, BigDecimal::add)` or a custom `Collector.of`.
6. **What does `Collectors.toMap` do on duplicate keys?** Throws `IllegalStateException` unless you provide a merge function.
7. **`findFirst` vs `findAny`?** `findFirst` respects encounter order (slower in parallel); `findAny` returns any element.
8. **Why avoid side effects in lambdas?** The runtime may reorder, elide (`count()`), or run them concurrently; results become non-deterministic (غير حتمي: قد تختلف النتيجة أو الترتيب بين التشغيلات).
9. **`Stream.iterate` vs `Stream.generate`?** `iterate` builds each element from the previous (needs `limit`/`takeWhile`); `generate` uses a supplier.
10. **When is a `for` loop better?** Index-based logic, early exit with complex state, hot paths where allocation matters, or when the stream version is harder to read.

## Exercises for the reader
1. Add `RiskReport.byCurrency` producing `Map<String, List<AccountRisk>>` with `groupingBy` + downstream `collectingAndThen`.
2. Implement `AccountSummary.dailyRunningBalance` returning a `TreeMap<LocalDate, BigDecimal>` using a sequential scan (why not a stream?).
3. Make `FxConversionResult.convertAll` parallel and prove with a test that totals are identical to the sequential run.

---

## Production deep dive

### Example 1: `p06_settlement.NettingEngine` (multilateral netting)
```mermaid
flowchart LR
    G[10,000 gross payments] -->|flatMap: payer -amt, payee +amt| L[signed legs]
    L -->|groupingBy currency, then participant, reducing BigDecimal::add| N[net positions]
    N -->|invariant: sum per currency == 0| V{balanced?}
    V -->|no| X[IllegalStateException - stop settlement]
    V -->|yes| S[greedy match largest payer with largest receiver]
    S --> I[at most n-1 instructions per currency]
```
**Why it matters.** Clearing (المقاصّة قبل التسوية) houses and treasury teams settle *net* positions: fewer transfers, lower liquidity (السيولة: توفر النقد للوفاء بالالتزامات)
needs and lower fees. A wrong net position means real money sent to the wrong bank.
**Expected behaviour.** Positions are grouped per currency (never netted across currencies), flat participants are
dropped, and `TreeMap` factories make output ordering deterministic. A randomised test with 10,000 payments proves that
replaying the instructions reproduces exactly the net positions.
**Failure scenarios.** An unbalanced input (corrupt or partial file) throws instead of producing instructions. Settlement
must stop, not "settle what we can". Netting is only legally valid under a netting agreement; this is the arithmetic, not the legal construct.

### Example 2: `p07_aml.StructuringDetector`
**Why it matters.** Splitting cash deposits to stay under a reporting threshold (حد يُطلق إجراءً عند تجاوزه) is itself a reportable offence in most
jurisdictions. Detection rules like this feed case management for human analysts.
**Techniques.** A record `AccountDay` as a composite grouping key (no `accountId + "|" + date` strings), filtering *before*
grouping to shrink the data, ordering alerts by total and then a stable key, and `Optional` only as a return type.
**Edge cases (حالة حدّية نادرة).** The band is inclusive at the bottom and exclusive at the threshold (tested at `8999.99` / `9000` / `9999.99`).
Non-cash deposits and different days are not combined. Production rules use rolling windows across days and channels.
**Security and privacy.** Alerts contain personal data and are subject to "tipping-off" restrictions: never expose them to
the customer, log them minimally, and restrict access by role.

## Stream rules for money
| Rule | Why |
|---|---|
| Sum with `reduce(BigDecimal.ZERO, BigDecimal::add)` or `reducing(...)` | `mapToDouble().sum()` loses cents |
| Use `toMap(k, v, merge)` or `groupingBy` | `toMap` without a merge function throws on duplicate keys |
| Use `TreeMap::new` / `LinkedHashMap::new` factories for reports | `HashMap` order is unspecified and changes |
| No side effects in `map`/`filter`/`peek` | they may be elided (`count()` on a sized stream skips `peek`) |
| Parallel only for CPU-bound, large, associative work, measured | the common pool is shared by the whole JVM |
| Don't `.get()` an `Optional` | use `orElseThrow(() -> new DomainException(...))` |

## Misconceptions (BAD/GOOD, tested)

The intuitive version of each idea below is wrong in a way that compiles and often passes simple tests. Each row has a BAD/GOOD pair in `module06.p12_misconceptions` and a test that shows the BAD version failing. Full explanations, simple examples, fixes and a module takeaway: [misconceptions.md](misconceptions.md).

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `peek` runs for every element | `count()` skips it, so the audit is empty | Side effects in `forEach`/loops |
| 2 | `toMap` keeps the last value | `IllegalStateException: Duplicate key` | Always pass a merge function |
| 3 | A stream can be traversed twice | `IllegalStateException` | Keep the source; `Supplier<Stream>` |
| 4 | `toList()` = `collect(toList())` | Unmodifiable, so `sort`/`add` throw | `toCollection(ArrayList::new)` when mutating |
| 5 | `orElse(f())` calls `f` only when empty | `f` runs every time | `orElseGet(() -> f())` |
| 6 | `filter`/`map` run when written | Nothing runs without a terminal op | Finish the pipeline; return results |

## Common pitfalls
- `Collectors.summingDouble` on amounts, or `BigDecimal.doubleValue()` inside a pipeline.
- `groupingBy` producing a `HashMap`, then the report order flips between runs.
- `Collectors.toMap` NPE when a value is `null`.
- Blocking I/O (HTTP, DB) inside a parallel stream: it starves the common `ForkJoinPool` for unrelated code.
- Reusing a consumed stream (`IllegalStateException`).
- Long pipelines nobody can debug. Extract named methods and intermediate records.

## Production checklist
- [ ] Money aggregations are exact (`BigDecimal`) and checked by an invariant (ثابت يجب أن يبقى صحيحاً دائماً) (totals, zero-sum).
- [ ] Output ordering is deterministic for anything a human or auditor compares.
- [ ] No hidden side effects; no parallel streams without a benchmark and a dedicated pool.
- [ ] Large datasets are processed in streaming fashion from the DB, not materialised in memory.

## Maps with streams: List -> Map, Map -> List, Map -> Map (`p13_maps`)

Code: `ListToMap`, `MapToList` and `MapToMap` (one method per idiom, each with a comment). Tests: `MapStreamsTest` (24 tests, all on the `Fixtures.sample()` transactions).

### Decision 1: how many values can a key have?
| Values per key | Collector | Result |
|---|---|---|
| exactly one (ids, IBANs) | `toMap(k, v)` | `Map<K, V>`; a duplicate is a bug, so it throws |
| many, combine into one | `toMap(k, v, merge)` or `groupingBy(k, reducing/counting/maxBy)` | `Map<K, V>` |
| many, keep them all | `groupingBy(k)` / `groupingBy(k, mapping(f, toList()))` | `Map<K, List<V>>` |
| only true / false | `partitioningBy(pred)` | `Map<Boolean, ...>`, **always both keys** |
| one element, several keys | `flatMap(e -> Stream.of(Map.entry(k1, e), Map.entry(k2, e)))` then group | e.g. transfer -> both accounts |

### Decision 2: what order does the reader need?
| Factory (last-but-one arg of `toMap`, 2nd arg of `groupingBy`) | Order |
|---|---|
| none (default `HashMap`) | unspecified, can change between runs/JDKs |
| `LinkedHashMap::new` | input (insertion) order; **required** when you sort a map by value |
| `TreeMap::new` | sorted keys; the default choice for reports |
| `() -> new EnumMap<>(Category.class)` | enum declaration order, fastest for enum keys |

### List -> Map, side by side
```java
// 1. lookup table: id -> element (ids unique: let a duplicate throw)
Map<String, Transaction> byId = txs.stream().collect(toMap(Transaction::id, Function.identity()));

// 2. combine duplicates: the merge function receives (oldValue, newValue)
toMap(Transaction::accountId, Transaction::amount, BigDecimal::add, TreeMap::new)     // sum
toMap(Transaction::accountId, Transaction::date, (first, later) -> first)              // keep first
toMap(Transaction::accountId, identity(), BinaryOperator.maxBy(byDate))                // keep max (latest tx)

// 3. same "sum per key" with groupingBy (use it when the value needs a downstream collector)
groupingBy(Transaction::accountId, TreeMap::new, reducing(ZERO, Transaction::amount, BigDecimal::add))

// 4. keep all values / only a field of each value / distinct values
groupingBy(Transaction::accountId)                                                     // Map<String, List<Transaction>>
groupingBy(Transaction::accountId, mapping(Transaction::id, toList()))                 // Map<String, List<String>>
groupingBy(Transaction::accountId, mapping(Transaction::currency, toCollection(TreeSet::new)))

// 5. nested: currency -> account -> net
groupingBy(Transaction::currency, TreeMap::new,
        groupingBy(Transaction::accountId, TreeMap::new, reducing(ZERO, Transaction::amount, BigDecimal::add)))

// 6. composite key: a record, not "A|2024-03-02"
groupingBy(t -> new AccountDay(t.accountId(), t.date()), ...)

// 7. maxBy returns Optional: unwrap it with collectingAndThen
groupingBy(Transaction::accountId, collectingAndThen(maxBy(byDate), Optional::orElseThrow))
```

### Map -> List (the reverse direction)
A `Map` has no `stream()`. Choose a view: `keySet().stream()`, `values().stream()` or `entrySet().stream()` (when you need both).
```java
balances.keySet().stream().sorted().toList();                                    // keys
balances.values().stream().reduce(ZERO, BigDecimal::add);                        // values -> one number
balances.entrySet().stream()                                                     // entries -> records (DTOs)
        .sorted(Map.Entry.comparingByKey())
        .map(e -> new Balance(e.getKey(), e.getValue()))
        .toList();
balances.entrySet().stream()                                                     // top-N by value, ties by key
        .sorted(Map.Entry.<String, BigDecimal>comparingByValue(reverseOrder())
                .thenComparing(Map.Entry.comparingByKey()))
        .limit(n).map(...).toList();
byAccount.values().stream().flatMap(List::stream).toList();                      // undo groupingBy (flatten)
idsByAccount.entrySet().stream()                                                 // flatten but keep the key
        .flatMap(e -> e.getValue().stream().map(id -> e.getKey() + ":" + id)).toList();
```

### Map -> Map
```java
// filter / transform values: entrySet -> toMap
balances.entrySet().stream().filter(e -> e.getValue().signum() > 0)
        .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new));
// transform keys: keys may collide ("acc-1" and " ACC-1 "), so the merge is REQUIRED
// invert 1:1   -> toMap(Entry::getValue, Entry::getKey)                       (throws if values repeat: good)
// invert many:1 -> groupingBy(Entry::getValue, mapping(Entry::getKey, toList()))
// merge two maps
Stream.concat(a.entrySet().stream(), b.entrySet().stream())
        .collect(toMap(Map.Entry::getKey, Map.Entry::getValue, BigDecimal::add, TreeMap::new));
// ...or without a stream (often clearer)
Map<String, BigDecimal> out = new TreeMap<>(a); b.forEach((k, v) -> out.merge(k, v, BigDecimal::add));
// sort by value: collect into a LinkedHashMap, otherwise the sort is lost
.sorted(byValueDesc).collect(toMap(Entry::getKey, Entry::getValue, (x, y) -> x, LinkedHashMap::new));
```
**New map -> stream. Same map, changed in place -> Map methods:** `replaceAll`, `merge`, `computeIfAbsent`,
`values().removeIf(...)`, `entrySet().removeIf(...)`.

### Traps (each one has a test)
| Trap | What happens | Fix |
|---|---|---|
| `toMap(k, v)` with a repeated key | `IllegalStateException: Duplicate key` | pass a merge function, or use `groupingBy` |
| `toMap` with a `null` value | `NullPointerException` (it uses `Map.merge`) | filter nulls, use `Optional`, or `collect(HashMap::new, (m, x) -> m.put(..), HashMap::putAll)` |
| no map factory in a report | `HashMap` order changes between runs | `TreeMap::new` / `LinkedHashMap::new` |
| sort by value into a plain `toMap` | the sort is lost (`HashMap`) | 4-arg `toMap(..., LinkedHashMap::new)` |
| `groupingBy` on a boolean condition | the empty side is **missing**, so `get(true)` is `null` | `partitioningBy` always has both keys |
| `toUnmodifiableMap` / `Stream.toList()` | read-only result, so `put`/`add` throw | copy into a mutable collection before changing it |
| transform keys without a merge | two old keys map to one new key, so it throws | always pass a merge when keys are computed |
| `BigDecimal` values in `Map.equals` | `1.0` and `1.00` are not equal | normalise the scale, or compare with `compareTo` |

### Interview Q&A on maps
1. **`toMap` vs `groupingBy`?** `toMap` makes one value per key (you choose the merge); `groupingBy` collects every value per key into a downstream collector (a `List` by default).
2. **How do you keep insertion order?** Use the 4-arg `toMap(k, v, merge, LinkedHashMap::new)` or `groupingBy(k, LinkedHashMap::new, downstream)`.
3. **How do you sort a map by value?** Stream `entrySet()`, `sorted(Map.Entry.comparingByValue())`, collect into a `LinkedHashMap`, or return a `List` of records.
4. **How do you invert a map?** For 1:1 use `toMap(getValue, getKey)`. For many:1 use `groupingBy(getValue, mapping(getKey, toList()))`.
5. **Why does `partitioningBy` exist when `groupingBy(pred)` works?** It always returns both `true` and `false` keys and uses a specialised 2-entry map.
6. **How do you go from `Map<K, List<V>>` back to `List<V>`?** `values().stream().flatMap(List::stream).toList()`.

---

## Practice exercises
How to practise: copy the acceptance test, delete the reference solution, implement until green, then compare with
`module06.p11_practice`.

### Exercise 1 - Monthly cash-flow report (`p11_practice.Exercise1MonthlyCashflow`)
**Scenario.** A budgeting screen shows, per month, money in, money out and net, and nudges the customer for months where they spent
more than they earned.
**Requirements.**
1. Group by `YearMonth`, chronologically ordered.
2. Inflow = sum of positive amounts; outflow = sum of absolute negative amounts; net = inflow - outflow.
3. Exact `BigDecimal` arithmetic (`3000.10 - 3500.10 == -500.00`).
4. `negativeMonths` lists months with a negative net.
**Hints.** `groupingBy(key, TreeMap::new, teeing(filtering(..., reducing(...)), filtering(..., reducing(...)), Cashflow::new))`.
**Acceptance tests.** `PracticeTest#exercise1_inflowOutflowNetPerMonthInOrder`, `#exercise1_monthWithOnlyOutflowHasZeroInflow`.
**Stretch.** Add a rolling 3-month average net with a loop (and explain why a loop is clearer there).

### Exercise 2 - Duplicate payment detector (`p11_practice.Exercise2DuplicatePaymentDetector`)
**Scenario.** Customers double-tap "pay", or clients retry (إعادة المحاولة) without an idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة). Operations wants a daily report of likely
duplicates to refund (استرداد المبلغ للعميل) proactively.
**Requirements.**
1. Duplicates share account, merchant (التاجر) and amount **by value** (`3.5` equals `3.50`).
2. They occur within a time window (boundary inclusive); each pair of time-neighbours is reported.
3. Deterministic output order; a non-positive window is rejected.
**Hints.** A private record key with `amount.stripTrailingZeros()`; sort each group by time, then compare neighbours.
**Acceptance tests.** `PracticeTest#exercise2_detectsDoubleTapsOnly`, `#exercise2_chainsAndValidation`.
**Stretch.** Exclude pairs where the second payment carries the same idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) key (already deduplicated upstream (الخدمة السابقة التي تستدعينا أو ترسل إلينا)).
