# Module 05: generics misconceptions

Code: `module05.p11_misconceptions`. Proof: `MisconceptionsTest`.

Most generics (الأنواع العامة) mistakes are *type-system* mistakes, so some BAD versions do not even compile; those are
shown as comments in the tests. The rest fail at runtime in a surprising place, which is the real danger.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | Raw types are generics without noise | A `String` ends up in `List<BigDecimal>`; CCE later | No raw types; `Collections.checkedList` at legacy borders |
| 2 | Arrays and lists type-check the same way | `ArrayStoreException` at runtime | Prefer `List<T>` to `T[]` |
| 3 | `(T) value` checks the type | Nothing is checked; caller fails (or never fails) | Class token + `type.cast` |
| 4 | Generic varargs (معاملات متغيرة العدد) is just an array | `String[] s = pickTwo("a","b")` throws CCE | Don't expose varargs arrays |
| 5 | `List<Integer>` is a `List<Number>` | Doesn't compile, so people reach for raw types | PECS (المنتج extends والمستهلك super) wildcards (حرف البدل ? في الأنواع العامة) |
| 6 | A `List<String>` knows it holds Strings | `List<String>` and `List<Integer>` share one `Class` | Pass types explicitly (typed keys) |

---

## 1. "Raw types are just generics without the noise"

**Why the intuition fails.** A raw type turns the checks off for every call made through it. Legacy code
adds a `String` to your `List<BigDecimal>` with only a warning, and then:

```java
for (BigDecimal a : amounts)   // ClassCastException HERE, far from the bad insert
```

This is *heap pollution (تلوث الكومة: متغير عام يشير إلى نوع خاطئ)*: a variable typed `List<BigDecimal>` refers to a list holding a `String`.

**Fix.** No raw types in new code. When handing a list to untyped code, pass
`Collections.checkedList(list, BigDecimal.class)` so the bad insert fails *at the insert*.
Code: `M01RawTypes`.

## 2. "Arrays and generic lists follow the same rules"

| | Arrays | Generics |
|---|---|---|
| Variance | covariant (تغاير: النوع يتبع اتجاه الوراثة): `String[]` **is an** `Object[]` | invariant (ثابت يجب أن يبقى صحيحاً دائماً): `List<String>` is **not** a `List<Object>` |
| Type known at runtime? | yes (reified) | no (erased) |
| Wrong store detected | at runtime: `ArrayStoreException` | at compile time |

**Fix.** Use lists in APIs. Code: `M02CovariantArrays`.

## 3. "A (T) cast checks the type"

**Why the intuition fails.** After erasure (محو الأنواع: معاملات النوع تختفي وقت التشغيل), `(T) x` becomes a cast to `Object`, so it checks nothing.

```java
Object o = settings.<Integer>get("fx.spread");   // returns a BigDecimal, no exception
Integer i = settings.get("fx.spread");           // ClassCastException in the CALLER
```

**Fix.** `public <T> T get(String key, Class<T> type) { return type.cast(values.get(key)); }`. The check
happens inside, with a clear message. Code: `M03UncheckedCast`.

## 4. "Generic varargs are just a convenient array"

**Why the intuition fails.** The *caller* creates the varargs array. Inside a generic method, the caller only
knows `T`'s erasure, so it creates an `Object[]`. Return it as `T[]` to a caller expecting `String[]`, and
you get a `ClassCastException` on a line with no visible cast.

**Fix.** Don't return or store a generic varargs array; return `List.of(a, b)`. Put `@SafeVarargs` only on
methods that just *read* the elements. Code: `M04GenericVarargs`.

## 5. "A List<Integer> can be used where a List<Number> is expected"

**Why the intuition fails.** If it could, `addDouble(List<Number> l)` would put a `Double` into your list
of integers. So `badSum(List<Number>)` rejects `List<Integer>`, and people copy lists or use raw types to
get around it.

**Fix: PECS (Producer `extends`, Consumer `super`).**

```java
double sum(List<? extends Number> values)                  // reads Numbers: any subtype list is fine
<T> void copy(List<? super T> dst, List<? extends T> src)  // reads Ts from src, writes Ts to dst
```

Code: `M05Pecs`.

## 6. "At runtime a List<String> knows it holds Strings"

**Why the intuition fails.** Erasure: `new ArrayList<String>().getClass() == new ArrayList<Integer>().getClass()`.
A registry keyed by `value.getClass()` stores a currency list and a limit list under the same key, so one
silently overwrites the other.

**Fix.** Use a typed key, `record Key<T>(String name, Class<T> type)`. The name gives the meaning and the
type gives the runtime check (EJ item 33). Code: `M06ErasedTypeArguments`.

---

## Hard topics, made simple

- **Erasure in one sentence.** The compiler checks generic types, then deletes them and inserts casts
  where values come *out*. So `new T()`, `new T[]`, `instanceof List<String>` and overloads that differ
  only by type argument are impossible.
- **Wildcard capture.** `List<?>` means "a list of *some* specific type I don't know". You can read
  `Object` from it but can't add anything except `null`. To swap elements, use a private generic helper
  method that "captures" the type.
- **Bounded type parameters vs wildcards.** Use `<T extends Comparable<? super T>>` when the *same* `T`
  must appear in several places (input and return). Use a wildcard when each parameter is independent.

## Module takeaway

Generics move type errors **from runtime to compile time**. Every raw type, unchecked cast and generic
array undoes that and moves the error back to runtime, usually on a different line. Keep the compiler
in charge: use wildcards for flexibility and class tokens when you need the type at runtime.
