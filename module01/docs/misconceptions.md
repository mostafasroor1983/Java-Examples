# Module 01: OOP and SOLID misconceptions

Each misconception below has a BAD/GOOD pair in `module01.p13_misconceptions` and a test in
`MisconceptionsTest` that shows the BAD version failing and the GOOD version holding.
Read the misconception, guess what breaks, then check the test.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | Private fields + getters/setters = encapsulation (التغليف: إخفاء الحالة الداخلية خلف الدوال) | `setBalance(-500)` is accepted | Protect invariants (ثابت يجب أن يبقى صحيحاً دائماً) with intent methods |
| 2 | Returning my list from a getter is read-only | `getTransactions().clear()` wipes the statement | Return copies or unmodifiable views |
| 3 | Inheritance (الوراثة من صنف أب) is for reuse | `addAll` counts every item twice | Prefer composition (التركيب: بناء الكائن من كائنات أخرى) |
| 4 | It compiles, so LSP holds | A sweep over accounts dies half-way | Subtypes keep the parent's promises |
| 5 | Constructors may call overridable methods | Label becomes `"card via null"` | Constructors call only private/final code |
| 6 | DIP = "add an interface" | `LocalDate.now()` makes rules untestable | Inject what has side effects (أثر جانبي: تغيير حالة خارج الدالة) or time |

---

## 1. "Encapsulation means private fields with getters and setters"

**Why the intuition fails.** The goal of encapsulation is that the object is *always valid*. A setter
hands that responsibility to every caller in the codebase.

```java
account.setBalance(new BigDecimal("-500"));   // BAD: compiles, runs, corrupts the account
```

**Fix.** Offer operations that carry the rule:

```java
public void withdraw(BigDecimal amount) {
    requirePositive(amount);
    if (balance.compareTo(amount) < 0) throw new IllegalStateException("insufficient funds");
    balance = balance.subtract(amount);
}
```

**Rule:** list the legal states first, then design the methods. No setter unless any value is legal.
Code: `M01SettersAreEncapsulation`.

## 2. "A getter that returns my list is read-only"

**Why the intuition fails.** Java returns references. The caller gets *your* `ArrayList`, not a copy.

```java
statement.getTransactions().clear();   // BAD: the statement is now empty
```

**Fix.** `return List.copyOf(transactions);` (a snapshot (لقطة متسقة للحالة في لحظة واحدة)) or `Collections.unmodifiableList(transactions)`
(a read-only *view* that still shows later changes). Choose the copy when callers may keep the list.

**Rule:** every mutable (قابل للتغيير بعد الإنشاء) object you return or accept is shared, so copy it.
Code: `M02LeakyGetters`.

## 3. "Inheritance is the way to reuse code"

**Why the intuition fails.** A subclass depends on the parent's *implementation*, not just its contract (عقد: ما تضمنه الدالة للمستدعي).
If the parent's `addAll` happens to call `add`, a subclass that counts in both methods double counts.
The parent can change that detail in any release and silently break you (the *fragile base class*).

```java
class BadCountingLog extends AuditBase {
    @Override public void add(String s)  { added++; super.add(s); }
    @Override public void addAll(Collection<String> c) { added += c.size(); super.addAll(c); } // + add() again
}
// addAll(["a","b","c"]) -> added == 6
```

**Fix.** Hold the parent as a field and forward to it (composition). Its internal calls never reach your code.

**Rule:** extend only for a real "is-a" with a parent designed and documented for extension.
Code: `M03InheritanceForReuse`.

## 4. "If the subclass compiles, it satisfies Liskov"

**Why the intuition fails.** LSP is behavioural: a subtype may not demand more (stronger preconditions (شرط مسبق يجب تحققه قبل التنفيذ)) or
promise less (weaker postconditions (شرط مضمون بعد التنفيذ), new exceptions). `FixedDeposit.withdraw` throwing
`UnsupportedOperationException` breaks every loop written against `Account`.

**Fix.** Split capabilities: `Account` (has a balance) and `Withdrawable extends Account`. A method that
withdraws takes `List<? extends Withdrawable>`; a fixed deposit can no longer be passed in. The bug moved
from runtime to compile time.

**Rule:** if an override throws "not supported", the hierarchy is wrong.
Code: `M04LspCompiles`.

## 5. "Calling an overridable method from a constructor is fine"

**Why the intuition fails.** Construction order is: parent constructor, *then* subclass field initialisers.
A virtual call from the parent constructor runs the subclass method on a half-built object.

```java
protected BadProcessor() { this.label = describe(); }      // subclass describe() reads network == null
```

**Fix.** Pass the finished value up: `super("card via " + network)`, or call only `private`/`final` methods.

**Rule:** do not let `this` escape (listeners, threads, virtual calls) until the constructor returns.
Code: `M05OverridableCallInConstructor`.

## 6. "Dependency inversion means adding an interface"

**Why the intuition fails.** The class still *creates* its own dependency. `LocalDate.now()` hides the
system clock and time zone; you cannot test "no settlement (التسوية: التحويل الفعلي للأموال بين الأطراف) on Saturday" on a Tuesday.

**Fix.** Inject a `Clock` (`Clock.systemUTC()` in production, `Clock.fixed(...)` in tests). The same applies
to random numbers, ids, HTTP clients and repositories.

**Rule:** if the code calls `new` or a static global for something with I/O, time or randomness,
it is not inverted.
Code: `M06HiddenDependencies`.

---

## Hard topics, made simple

- **LSP in one sentence:** *callers written for the parent must not be able to tell they got a child.*
  Check three things for each override: accepts at least the same inputs, returns at least the same
  guarantees, throws no new kinds of failure.
- **Aggregate (DDD) in one sentence:** *the unit that must be consistent after every operation.* A
  `PaymentInstruction` and its approvals are one aggregate. Change it only through its root, and one
  transaction changes one aggregate.
- **Ports and adapters (المعمارية السداسية: منافذ ومحوّلات):** the domain defines the interface it *needs* (`AccountRepository`), and
  infrastructure implements it. Dependencies point inwards, so the domain compiles without a database.

## Module takeaway

Design objects around **rules that must always hold**, and make the compiler enforce as many of them
as possible. Use small types, intent methods, composition and injected dependencies.
