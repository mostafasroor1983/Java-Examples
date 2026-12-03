# Module 02: equality and immutability misconceptions

Code: `module02.p13_misconceptions` (one class per misconception, each with a BAD and a GOOD version).
Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | Overriding `equals` is enough | A `HashSet` keeps two "equal" payment ids | Override `equals` and `hashCode` together |
| 2 | A subclass can add a field and stay equal | `a.equals(b)` but not `b.equals(a)` | Value classes are final; compose instead |
| 3 | `BigDecimal.equals` compares numbers | `10.0` ≠ `10.00` | Fix the scale at the boundary, or use `compareTo` |
| 4 | `final` field = immutable (غير قابل للتغيير بعد الإنشاء) | The caller's list changes your object | Copy mutable (قابل للتغيير بعد الإنشاء) inputs |
| 5 | Records are deeply immutable | `batch.paymentIds().add(...)` works | Copy in the compact constructor |
| 6 | Records compare all data by value | Same signature bytes, not equal | No array components, or override with `Arrays.equals` |

---

## 1. "Overriding equals is enough"

**Why the intuition fails.** A hash collection works in two steps: `hashCode()` chooses a bucket (خانة في جدول التجزئة), then
`equals` is checked *only inside that bucket*. With the default identity hash code, two equal ids land in
different buckets and are never compared.

```java
set.add(new BadPaymentId("p-1"));
set.add(new BadPaymentId("p-1"));   // size == 2, contains(new BadPaymentId("p-1")) == false
```

**Fix.** Derive `hashCode` from the same fields as `equals` (`Objects.hash(value)`), or use a `record`.
**Rule:** equal objects ⇒ equal hash codes. Code: `M01EqualsWithoutHashCode`.

## 2. "A subclass can add a value field and still be equal to its parent"

**Why the intuition fails.** `equals` must be *symmetric*. The parent ignores the tag, the child checks it,
so `amount.equals(taggedAmount)` is true and `taggedAmount.equals(amount)` is false. A `List.contains`
or `HashSet` result then depends on which object happens to call `equals`.

**Fix.** Make value types `final` (records already are) and compose: `record Fee(Money amount, String tag)`.
**Rule:** you cannot extend an instantiable class with a value field and keep the contract (عقد: ما تضمنه الدالة للمستدعي) (EJ item 10).
Code: `M02SubclassEquality`.

## 3. "BigDecimal.equals compares the numeric value"

**Why the intuition fails.** `BigDecimal` is *unscaled value + scale*. `equals` and `hashCode` use both:

```java
new BigDecimal("10.0").equals(new BigDecimal("10.00"))      // false
new BigDecimal("10.0").compareTo(new BigDecimal("10.00"))   // 0
```

A `HashSet<BigDecimal>` or `Map<BigDecimal, …>` therefore treats them as different amounts.

**Fix.** Normalise once at the system boundary: `setScale(currency.getDefaultFractionDigits(), HALF_EVEN)`.
Do not use `stripTrailingZeros()` alone for money: `100` becomes `1E+2`.
**Rule:** for money, the scale is part of the value, so make it canonical. Code: `M03BigDecimalEquals`.

## 4. "A final field makes the object immutable"

**Why the intuition fails.** `final` freezes the *reference*. The list behind it is still mutable, and if
you stored the caller's list, the caller can change your object later (aliasing (تعدد المراجع إلى الكائن نفسه)).

**Fix.** `this.names = List.copyOf(names);` (an immutable copy that also rejects nulls).
**Rule:** immutable = final fields + no mutators + no shared mutable parts. Code: `M04FinalIsImmutable`.

## 5. "Records are deeply immutable"

**Why the intuition fails.** A record is *shallowly* immutable. The accessor returns the stored list as is.

```java
record BadBatch(String id, List<String> paymentIds) {}
badBatch.paymentIds().add("p-999");   // the "approved" batch just changed
```

**Fix.**

```java
record GoodBatch(String id, List<String> paymentIds) {
    GoodBatch { paymentIds = List.copyOf(paymentIds); }
}
```

**Rule:** copy every mutable component in the compact constructor. Code: `M05RecordsAreDeeplyImmutable`.

## 6. "Records compare all their data by value"

**Why the intuition fails.** The generated `equals` uses `Objects.equals` per component, and for arrays that
means *reference* equality. Two records with identical bytes are different, and `toString` prints `[B@1a2b3c`.

**Fix.** Prefer a `List` or a dedicated value type. If you must use an array, clone it in and out and
override `equals`/`hashCode`/`toString` with `Arrays.equals`/`Arrays.hashCode`.
**Rule:** a record has value semantics only if all its components do. Code: `M06RecordArrayEquality`.

---

## Hard topics, made simple

- **Why hashCode affects correctness, not just speed.** `HashMap.get` computes the hash, goes to one bucket,
  and only then calls `equals`. A wrong hash means the right entry is never even looked at.
- **Mutable keys.** Changing a field used in `hashCode` *after* insertion leaves the entry in the old bucket.
  `get` looks in the new bucket and finds nothing (see `p02_mutablekey`).
- **Value vs entity.** A *value* (Money, Iban) is equal by content and should be immutable. An *entity*
  (Account) has an identity (an id) that stays the same while its state changes, so its equality uses the id only.

## Module takeaway

Equality, hashing (التجزئة: تحويل المفتاح إلى رقم) and immutability are one design decision: **decide what makes two objects the same,
make that data immutable, and derive `equals`/`hashCode` from exactly that data.**
