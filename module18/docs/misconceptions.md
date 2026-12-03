# Module 18: misconceptions Effective Java warns about

Code: `module18.misconceptions`. Proof: `MisconceptionsTest`.
For each item, the book's advice is a fix for a specific wrong intuition. Here is the intuition, the
failure, and the item.

| # | Item | The intuition | What actually happens | Rule |
|---|---|---|---|---|
| 1 | 13 | `clone()` gives an independent copy | The copy shares arrays with the original | Copy constructors (منشئ يأخذ كائناً من النوع نفسه وينسخه) |
| 2 | 50 | Validating arguments is enough | Caller mutates a `Date` after validation | Copy, then validate; immutable (غير قابل للتغيير بعد الإنشاء) types |
| 3 | 58 | Nested iterators make all pairs | 3 pairs instead of 9 | for-each |
| 4 | 14, 61 | Hand-written comparators are simple | `1000 == 1000` is false; `MIN - 1` overflows | `Integer.compare`, `comparing*` |
| 5 | 35 | `ordinal()` is a handy id | Inserting a constant changes stored meaning | Explicit codes |
| 6 | 55 | Optional everywhere removes nulls | `Optional` itself is null; three empty states | Optional only as a return type |

---

## 1. Item 13: "clone() gives me an independent copy"

**Why the intuition fails.** `super.clone()` copies fields one by one. Array and collection fields still
point to the *same* objects. `Cloneable` is also odd: it has no `clone` method, it changes the behaviour
of a protected method in `Object`, and it doesn't work well with `final` fields.

**Fix.** Use a copy constructor or factory that copies mutable (قابل للتغيير بعد الإنشاء) parts, or make the type immutable.
Code: `M01CloneIsShallow`.

## 2. Item 50: "Validating constructor arguments is enough"

**Why the intuition fails.** A mutable argument can change *after* validation, by the caller later or
by another thread in between (TOCTOU, time-of-check to time-of-use).

**Fix.** Copy *first*, then validate the copy. Even better, accept immutable types (`Instant`,
`LocalDate`, `List.copyOf`). Code: `M02CopyBeforeValidate`.

## 3. Item 58: "Nested iterator loops give all pairs"

**Why the intuition fails.** `outer.next()` inside the inner loop advances the outer iterator. When the
lists have equal sizes there's no exception, just wrong data. Code: `M03NestedIterators`.

## 4. Items 14 and 61: "A hand-written comparator is simple"

```java
(a, b) -> a < b ? -1 : (a == b ? 0 : 1)   // Integer: == compares references, so 1000 vs 1000 returns 1
(a, b) -> a - b                           // overflow: MIN_VALUE - 1 > 0
```

**Fix.** `Integer::compare`, `Comparator.comparingInt(Payment::priority).thenComparing(Payment::id)`.
Code: `M04BrokenComparators`.

## 5. Item 35: "ordinal() is a convenient id"

**Why the intuition fails.** Ordinals are positions. Adding, removing or reordering constants silently
changes the meaning of every stored number. JPA's `@Enumerated(ORDINAL)` (the default!) has the same bug.

**Fix.** Use an explicit `code` field with a `fromCode` lookup, or persist `name()` (and never rename
constants), e.g. `@Enumerated(EnumType.STRING)` in JPA. Code: `M05OrdinalPersistence`.

## 6. Item 55: "Use Optional everywhere to get rid of nulls"

**Why the intuition fails.** `Optional` is a reference too, so it can be `null`. `Optional<List<T>>` has
three ways of saying "nothing". Optional fields and parameters add allocation and noise without adding safety.

**Fix.** Use `Optional` only as a return type for "maybe a value". Return empty collections, and consume
with `map`/`orElse`/`orElseThrow`. Code: `M06OptionalMisuse`.

---

## Hard topics, made simple

- **Why `equals` can't be extended with a value field (item 10):** symmetry and transitivity can't both hold
  when a subclass adds state, so prefer composition (التركيب: بناء الكائن من كائنات أخرى) (see module02 M02).
- **Serialization (التسلسل: تحويل الكائن إلى بايتات) is a hidden constructor (items 85–90):** `readObject` creates objects without running
  your constructor, so invariants (ثابت يجب أن يبقى صحيحاً دائماً) and defensive copies (نسخة دفاعية تمنع التعديل من الخارج) are skipped. Avoid Java serialization. If you
  must use it, use the serialization-proxy pattern, or records, which deserialise through the canonical
  constructor.
- **Generics (الأنواع العامة) and variance (items 26–33):** prefer lists to arrays, use PECS (المنتج extends والمستهلك super) wildcards (حرف البدل ? في الأنواع العامة), and use
  `Class<T>` tokens when you need the type at runtime (see module05).

## Module takeaway

Most Effective Java items share one rule: **prefer immutability and the library's tested building
blocks** (records, `List.copyOf`, `Integer.compare`, `EnumMap`, try-with-resources) **over clever hand-written
mechanisms** (`clone`, ordinals, manual comparators, finalizers (دالة إنهاء قديمة لا يُضمن تنفيذها)).
