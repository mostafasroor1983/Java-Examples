# Module 07: modern Java misconceptions

Code: `module07.p10_misconceptions`. Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | A record is a safe value type | `new Money(-5, "eur")` and nulls accepted | Validate in the compact constructor |
| 2 | `default` makes a sealed switch safer | A new subtype silently becomes "IGNORED" | No `default` on sealed switches |
| 3 | `default` catches null | `NullPointerException` | `case null ->` |
| 4 | `var` + `<>` infers what I meant | `ArrayList<Object>` | Give the type argument |
| 5 | A text block is exactly what I see | Hidden trailing `\n` breaks signatures | Closing `"""` on the last line |
| 6 | Each `case` runs alone | Premium charged both fees | Arrow-form switch |

---

## 1. "A record is a safe value type out of the box"

**Why the intuition fails.** The generated constructor accepts any arguments. Records give you
`equals`/`hashCode`/`toString` and final fields, but they don't check anything.

```java
record Money(BigDecimal amount, String currency) {
    Money {                                         // compact constructor: runs before field assignment
        Objects.requireNonNull(amount); Objects.requireNonNull(currency);
        if (amount.signum() < 0) throw new IllegalArgumentException("negative");
        if (!currency.matches("[A-Z]{3}")) throw new IllegalArgumentException("ISO code");
        amount = amount.setScale(2, HALF_EVEN);     // normalise: reassign the parameter
    }
}
```

Code: `M01RecordsValidate`.

## 2. "A default branch makes a sealed switch safer"

**Why the intuition fails.** `sealed` lets the compiler check **exhaustiveness (شمولية: تغطية كل الحالات الممكنة)**. A `default` branch turns
that off: add `Refunded` next year and every switch with `default` still compiles, and handles refunds (استرداد المبلغ للعميل)
wrongly.

**Fix.** List every permitted subtype and leave out `default`. Adding a subtype then breaks the build at
every switch that has to decide what to do with it. Code: `M02DefaultHidesNewCases`.

## 3. "A pattern switch handles null in default"

**Why the intuition fails.** To stay compatible with old code, `switch (x)` throws NPE when `x == null`
unless there is an explicit `case null`. `default` never matches null.

**Fix.** `case null -> "missing"` or `case null, default -> …`. Code: `M03SwitchOnNull`.

## 4. "var with a diamond infers the type I meant"

**Why the intuition fails.** `var` looks only at the right-hand side. With `new ArrayList<>()` there's
nothing to infer from, so it becomes `ArrayList<Object>`.

**Fix.** `var amounts = new ArrayList<BigDecimal>();` or `List<BigDecimal> amounts = new ArrayList<>();`.
Use `var` when the type is obvious from the right-hand side. Code: `M04VarInfersObject`.

## 5. "A text block contains exactly the text I see"

**Why the intuition fails.** With the closing `"""` on its own line, the string ends with `\n`. Signatures,
hashes and exact comparisons fail, and the difference is invisible in logs.

```java
"""
{"id":"p-1"}
"""            // == "{\"id\":\"p-1\"}\n"
"""
{"id":"p-1"}"""  // == "{\"id\":\"p-1\"}"
```

Also note that indentation is removed relative to the *least indented* line, *including the closing
delimiter*. `\` at a line end joins lines, and `\s` keeps a trailing space. Code: `M05TextBlockNewline`.

## 6. "Each case of a switch runs on its own"

**Why the intuition fails.** The colon form falls through without `break`.

**Fix.** The arrow form never falls through. As a switch *expression* it must also cover every input
(an enum switch without `default` is checked for exhaustiveness). Code: `M06SwitchFallThrough`.

---

## Hard topics, made simple

- **Sealed + records = algebraic data types.** "A payment event is *exactly one of* these shapes, and each
  shape has these fields." The compiler then verifies you handled every shape. This replaces the
  visitor pattern in most code.
- **Pattern dominance.** In a pattern switch, cases are checked top to bottom, and a case that can never
  match because an earlier one is broader (`case Payment p` before `case Payment p when p.big()`) is a
  compile error. Put specific and guarded cases first.
- **Record patterns (نمط السجل: فحص النوع وتفكيك الحقول معاً).** `case Captured(var id, Money(var amt, var ccy)) ->` deconstructs nested records in one
  step. It's still type-safe and still checked for exhaustiveness.

## Module takeaway

Modern Java features push checks **into the compiler**: exhaustive switches, records, sealed hierarchies (تسلسل مختوم: الأنواع الفرعية محددة مسبقاً).
They only help if you don't disable them (`default`, unvalidated records, `var` that infers `Object`).
