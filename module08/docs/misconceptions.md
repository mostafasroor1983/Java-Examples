# Module 08: exception-handling misconceptions

Code: `module08.p10_misconceptions`. Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | Catch + log = handled | Failed payment reported as SETTLED | Handle, propagate (تمرير الشيء أو انتشاره عبر الطبقات أو الخيوط), or return an explicit failure |
| 2 | `return` in `finally` is harmless | The exception disappears | `finally` is for cleanup only |
| 3 | Rethrow with the same message | Original type and stack trace lost | Always pass the cause |
| 4 | try/finally close = try-with-resources | Close failure hides the real error | try-with-resources (suppressed exceptions (استثناء مكبوت مرفق بالاستثناء الأساسي)) |
| 5 | Retry (إعادة المحاولة) everything | Permanent errors retried; double payments | Retry only transient + idempotent (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) |
| 6 | Messages are safe for clients | Card numbers in API errors | Error code + reference id; redacted (حجب البيانات الحساسة) logs |

---

## 1. "Catching and logging is handling"

**Why the intuition fails.** After the `catch`, execution continues as if nothing happened, so the code
that follows reports success. The only record of the failure is a log line.

**Fix.** Catch only where you can do something useful: retry, use a fallback (بديل احتياطي عند الفشل), compensate, or turn it into
a domain result (`FAILED`). Otherwise let it propagate to a boundary that maps it to a response or a
dead-letter queue (طابور الرسائل الميتة التي فشلت معالجتها). **Test question:** "after this catch block, is the system state correct?"
Code: `M01CatchAndLog`.

## 2. "A return in finally is harmless"

**Why the intuition fails.** If `finally` completes abruptly (`return`, `throw`, `break`), whatever
`try` was doing is thrown away, including an exception in flight.

```java
try { debit(); return "DEBITED"; } finally { return "DONE"; }   // a failed debit returns "DONE"
```

Code: `M02ReturnInFinally`.

## 3. "Rethrowing with the same message keeps the information"

**Why the intuition fails.** `new PaymentException(e.getMessage())` throws away the original exception's
type, stack trace and cause chain. The trace now starts in your wrapper.

**Fix.** `throw new PaymentException("charge failed for " + paymentId, e);`. Add context and keep the cause.
Code: `M03WrappingLosesCause`.

## 4. "try/finally + close() is the same as try-with-resources"

**Why the intuition fails.** If both the body and `close()` throw, the exception from `finally` wins and
the real failure is gone.

**Fix.** try-with-resources throws the *body's* exception and attaches the close failure under
`getSuppressed()`. Resources are closed in reverse order of opening. Code: `M04CloseMasksFailure`.

## 5. "Retrying on any exception makes calls reliable"

**Why the intuition fails.** There are three kinds of failure:

| Kind | Examples | Retry? |
|---|---|---|
| Permanent | invalid IBAN (رقم الحساب المصرفي الدولي), 400, 422, insufficient funds | **never**; fail fast |
| Transient | timeout (مهلة زمنية قصوى), 503, 429, connection reset | yes, with a limit, backoff and jitter (عشوائية في التأخير لمنع تزامن المحاولات) |
| Unknown outcome | timeout *after* the request was sent | only with an **idempotency key (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة)** |

**Fix.** Retry an explicit allow-list of transient exceptions, a limited number of times, and only for
idempotent operations. Code: `M05RetryEverything`.

## 6. "Exception messages are safe to show to clients"

**Why the intuition fails.** Messages often contain input values (PANs (رقم البطاقة الأساسي), IBANs, emails) or internals
(SQL, hostnames). Returning them leaks data and breaks PCI DSS (معيار أمان بيانات بطاقات الدفع) / GDPR.

**Fix.** The client gets `{code: "PAYMENT_REJECTED", reference: "<uuid>"}`. The log gets the same
reference with a redacted message, so support can connect the two. Code: `M06LeakyMessages`.

---

## Hard topics, made simple

- **Checked vs unchecked.** Use checked exceptions (استثناء يُلزم المترجم بمعالجته) only when the caller *can and should* recover
  (rare in services). Most failures are unchecked and handled at a boundary (controller advice,
  message listener, scheduler).
- **Failure atomicity (الذرّية: تنفيذ العملية كوحدة لا تتجزأ).** After a failed call the object should be unchanged. Validate everything before
  mutating anything, or work on a copy and swap it in at the end (EJ item 76).
- **Exceptions and transactions (Spring).** `@Transactional` rolls back on *unchecked* exceptions by
  default, **not on checked ones**. If you catch the exception inside the transactional method, nothing
  rolls back.

## Module takeaway

An exception is a **message about state**. Every `catch` must leave the system in a correct, observable
state: handled, propagated with its cause, or turned into an explicit result. Clients see codes, and
operators see the full but redacted details.
