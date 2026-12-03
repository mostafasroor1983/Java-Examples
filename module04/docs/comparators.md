# Module 04: Comparators, from beginner to advanced

Code: `module04.p13_comparators`. Proof: `ComparatorsTest` (one nested class per lesson).
Every lesson sorts the same `Payment` record (`id`, `merchant`, `amount`, `status`, `createdAt`, nullable
`reference`), so you can compare lessons side by side.

| # | Level | Lesson | One-line rule |
|---|---|---|---|
| 1 | Beginner | `C01ComparableNaturalOrder` | `compareTo`: only the sign matters; use `Long.compare`, never `a - b` |
| 2 | Beginner | `C02ComparatorBasics` | Prefer `Comparator.comparing(...)`; `list.sort` is in place |
| 3 | Beginner | `C03KeyExtractors` | `comparing(key)`, `comparingLong(key)`, `comparing(key, keyOrder)` |
| 4 | Intermediate | `C04MultiKeySorting` | `thenComparing` for ties; `reversed()` flips everything to its left |
| 5 | Intermediate | `C05NullHandling` | `nullsLast` around the element order OR around the key order |
| 6 | Intermediate | `C06TextOrdering` | Case, accents (`Collator`), numbers in text (natural order) |
| 7 | Intermediate | `C07CustomRankOrdering` | Enum order = declaration order; rank tables; `indexOf` returns -1 |
| 8 | Advanced | `C08ComparatorContract` | Antisymmetric, transitive, ties interchangeable; test it |
| 9 | Advanced | `C09ConsistentWithEquals` | Sorted collections use `compare`, not `equals` |
| 10 | Advanced | `C10SortedCollectionsAndQueues` | Heaps aren't sorted or FIFO; never mutate a sort key in place |
| 11 | Advanced | `C11StreamsStabilityTopN` | Stable sorts, `maxBy` collectors, top-N heap (الكومة), cache expensive keys |
| 12 | Advanced | `C12DynamicSortSpec` | Allow-list fields, compose, always end with a unique tie-breaker |

---

## Beginner

### 1. Comparable: the natural order

A type implements `Comparable<T>` when it has one obvious order. `a.compareTo(b)` is negative if `a` comes first,
zero if they tie, and positive if `a` comes after.

```java
record AccountId(long value) implements Comparable<AccountId> {
    public int compareTo(AccountId o) { return Long.compare(value, o.value); }
}
"c".compareTo("a")   // 2, not 1: test the sign (< 0, == 0, > 0), never == -1 or == 1
```

`String`'s natural order is by char code, so `"10" < "9"` and `"Zeta" < "alpha"`. Lesson 6 fixes both.

### 2. Comparator: an order defined outside the type

```java
Comparator<Payment> a = new Comparator<>() { public int compare(Payment x, Payment y) { return x.amount().compareTo(y.amount()); } };
Comparator<Payment> b = (x, y) -> x.amount().compareTo(y.amount());
Comparator<Payment> c = Comparator.comparing(Payment::amount);       // preferred
```

| Call | Effect |
|---|---|
| `list.sort(cmp)` | in place; throws on `List.of(...)` |
| `stream().sorted(cmp).toList()` | new list |
| `Collections.max(c, cmp)` | throws `NoSuchElementException` when empty |
| `stream().max(cmp)` | `Optional`, safe when empty |
| `cmp.reversed()`, `Comparator.reverseOrder()` | reversed order |

### 3. Key extractors

```java
Comparator.comparing(Payment::amount)                                  // Comparable key
Comparator.comparingLong(Payment::id)                                  // primitive key, no boxing
Comparator.comparing(Payment::merchant, String.CASE_INSENSITIVE_ORDER) // key with its own order
Comparator.comparing(p -> p.amount().abs())                            // derived key
```

`BigDecimal` keys compare by value: `10.0` and `10.00` tie.

## Intermediate

### 4. Several keys, and where `reversed()` goes

```java
Comparator.comparing(Payment::merchant)                        // A→Z
          .thenComparing(Payment::amount, Comparator.reverseOrder()) // biggest first, this key only
          .thenComparingLong(Payment::id);                     // unique: fully deterministic
```

**Trap:** `comparing(merchant).thenComparing(amount).reversed()` also flips merchants (التاجر) to Z→A.
**Compile trap:** `comparing(p -> p.merchant()).reversed()` doesn't compile because `p` is inferred as `Object`.
Use `Payment::merchant`, `(Payment p) -> ...`, or `Comparator.<Payment, String>comparing(...)`.

### 5. Nulls

| Where the null is | Fix |
|---|---|
| The element (`[p1, null, p2]`) | `Comparator.nullsFirst(BY_ID)` |
| The key (`p.reference() == null`) | `comparing(Payment::reference, nullsLast(naturalOrder()))` |
| A `TreeMap` key | `new TreeMap<>(nullsFirst(naturalOrder()))`; a natural-order TreeMap throws NPE |

### 6. Text people can read

| Problem | Natural order | Fix |
|---|---|---|
| Case | `"Zeta" < "alpha"` | `String.CASE_INSENSITIVE_ORDER.thenComparing(naturalOrder())` |
| Accents | `"éclair"` after `"zebra"` | `Collator.getInstance(locale)`; `PRIMARY` strength ignores accents and case |
| Numbers in text | `"INV-10" < "INV-2"` | `C06TextOrdering.NATURAL`: digit runs compared as numbers of any length |

The `thenComparing(naturalOrder())` matters: on its own, `CASE_INSENSITIVE_ORDER` makes "acme" and "ACME" tie,
so a `TreeSet` keeps only one of them (lesson 9).

### 7. Business order

- Enums compare by declaration order. That's fine for a lifecycle, but reordering constants changes every sort.
- An explicit rank (`EnumMap<Status, Integer>`) documents an order like "FAILED first" where it is used.
- `comparingInt(preferred::indexOf)` puts **unknown** values first (`-1`). Rank unknown values as
  `preferred.size()`, then alphabetically.

## Advanced

### 8. The contract

1. Antisymmetric: `sgn(compare(x, y)) == -sgn(compare(y, x))`.
2. Transitive: `x > y` and `y > z` ⇒ `x > z`.
3. Ties are interchangeable: `compare(x, y) == 0` ⇒ `x` and `y` order the same way against any `z`.

| Comparator | Breaks | Symptom |
|---|---|---|
| `(a, b) -> a - b` | correctness, transitivity | `MIN_VALUE` sorts after `1` |
| `a < b ? -1 : a == b ? 0 : 1` on `Integer` | antisymmetry | `1000` vs `1000` is "greater" both ways |
| "within 5 cents is equal" | transitivity | `TreeSet` keeps 1 or 2 of {0, 4, 8} depending on insertion order |

None of these throws at the comparator. `List.sort` may throw *"Comparison method violates its general
contract (عقد: ما تضمنه الدالة للمستدعي)!"*, but only for some inputs above ~32 elements, so tests with small lists miss it. Check hand-written
comparators with `C08ComparatorContract.violations(cmp, samples)`. If you need "close values are equal", bucket (خانة في جدول التجزئة)
them first (`comparingInt(c -> Math.floorDiv(c, 10))`); that is a real order.

### 9. Sorted collections use `compare`, not `equals`

`TreeSet`/`TreeMap`/`ConcurrentSkipListSet`/`ConcurrentSkipListMap` treat `compare == 0` as "same key".

```java
new TreeSet<>(comparing(Payment::amount))   // two different 10.00 payments: one is silently dropped
comparing(Payment::amount).thenComparingLong(Payment::id)   // fixed: unique tie-breaker
new HashSet<>(List.of(new BigDecimal("2.0"), new BigDecimal("2.00"))).size()   // 2 (equals uses the scale)
new TreeSet<>(List.of(new BigDecimal("2.0"), new BigDecimal("2.00"))).size()   // 1 (compareTo ignores it)
```

Sometimes this is what you want: `new TreeMap<>(String.CASE_INSENSITIVE_ORDER)` is a case-insensitive lookup table.

### 10. Sorted maps and priority queues (including the concurrent ones)

- `PriorityQueue`/`PriorityBlockingQueue` iterate in **heap order**. Only `poll`/`take` give priority order.
- Equal priorities come out in **no particular order**. In the test, A..E with equal priority drain as A, E, D, C, B.
  Add an arrival sequence (`AtomicLong`) as the last key for FIFO among equals.
- `new ConcurrentSkipListMap<>(Comparator.reverseOrder())` is a thread-safe (آمن عند الاستخدام من عدة خيوط معاً) newest-first index.
- Mutating a field the comparator reads while the element is inside a `TreeSet`, `TreeMap` or heap leaves it
  in the wrong place: `contains` and `remove` return `false`. Remove it, change it, then add it back.

### 11. Streams, stability, top-N, expensive keys

- `List.sort` and `Stream.sorted` are **stable**: sorting by time and then by merchant leaves each merchant's
  payments in time order.
- `toMap(merchant, identity(), BinaryOperator.maxBy(cmp))` gives the largest payment per merchant without wrapping
  each value in an `Optional`. `groupingBy(key, () -> new TreeMap<>(cmp), downstream)` gives groups in a chosen order.
- Top-N: `sorted().limit(n)` is O(m log m). A size-n min-heap is O(m log n) with O(n) memory, and it works on streams.
- `comparing(fn)` calls `fn` about 2·m·log m times. For an expensive `fn` (FX conversion, lookup), compute the
  keys once into a map first.

### 12. A comparator built from user input

`?sort=merchant:asc,amount:desc` → allow-listed field comparators, composed with `thenComparing`, **always** ending
with `id`, so page 2 never repeats or skips rows. Unknown fields, bad directions and repeated fields are rejected
with a message.

---

## Interview one-liners

- "Comparable is the type's one natural order; Comparator is any other order, defined outside the type."
- "I never subtract in a comparator; `Integer.compare` can't overflow (تجاوز السعة الرقمية)."
- "`reversed()` applies to the whole chain, so I reverse one key with `thenComparing(key, reverseOrder())`."
- "TreeSet and TreeMap use the comparator for equality, so I always end with a unique tie-breaker."
- "PriorityQueue isn't sorted and isn't FIFO for ties; I add a sequence number."
- "If a sort key changes, I remove the element, update it and re-insert it."

## Module takeaway

A comparator is a small piece of code that every sort, sorted collection and priority queue **trusts
completely**. Build comparators from the library factories (`comparing`, `thenComparing`, `nullsLast`,
`reverseOrder`), end with a unique key, never subtract, and test hand-written ones against the contract.
