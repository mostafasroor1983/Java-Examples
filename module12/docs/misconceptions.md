# Module 12: CompletableFuture misconceptions

Code: `module12.p11_misconceptions`. Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | `thenApply` runs asynchronously | Runs on the caller if already complete | `thenApplyAsync(fn, executor)` for slow work |
| 2 | Handlers get the thrown exception | They get `CompletionException` | Unwrap before classifying |
| 3 | `cancel(true)`/`orTimeout` stop the work | The task keeps running | Cancel the executor's `Future`; idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة) |
| 4 | `allOf` fails fast | Waits for the slowest | Build fail-fast (فشل سريع: الإبلاغ عن الخطأ فوراً) explicitly |
| 5 | `supplyAsync()` is fine for I/O | Blocks the JVM-wide common pool | Always pass an executor |
| 6 | `thenApply` ≈ `thenCompose` | Nested future completes too early | Returns a future → `thenCompose` |

---

## 1. "thenApply runs my function asynchronously"

**Which thread runs a stage?**

| Method | Runs on |
|---|---|
| `thenApply(fn)` | the thread that completes the previous stage, **or the caller** if it's already complete |
| `thenApplyAsync(fn)` | `ForkJoinPool.commonPool()` |
| `thenApplyAsync(fn, ex)` | `ex` |

So a slow function in `thenApply` on a cached (completed) future runs on your request thread.
Code: `M01ThenApplyIsNotAsync`.

## 2. "exceptionally receives the exception that was thrown"

**Why the intuition fails.** Once an exception passes through a dependent stage, it is wrapped in a
`CompletionException`. `join()` throws `CompletionException` and `get()` throws `ExecutionException`.

```java
static Throwable unwrap(Throwable t) {
    while ((t instanceof CompletionException || t instanceof ExecutionException) && t.getCause() != null)
        t = t.getCause();
    return t;
}
```

Code: `M02WrappedExceptions`.

## 3. "cancel(true) stops the running task"

**Why the intuition fails.** A `CompletableFuture` doesn't know which thread is computing it, so
`mayInterruptIfRunning` is ignored. Cancel, `orTimeout` and `completeOnTimeout` only change the *result*
that waiters see. The task keeps running, and the payment may still be sent.

**Fix.** For interruptible local work, `executor.submit(...)` and cancel that `Future`. For remote calls,
**use idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة)**: a cancelled request may still have reached the bank. Code: `M03CancelDoesNotInterrupt`.

## 4. "allOf fails as soon as one future fails"

**Why the intuition fails.** `allOf` completes only after *every* input has completed. A fast rejection
waits for the slowest check.

**Fix.** Complete a result future exceptionally from each input's `whenComplete` (see `goodAll`), and cancel
the remaining work where possible. On Java 21, `StructuredTaskScope.ShutdownOnFailure` does this for you
(module13). Code: `M04AllOfWaitsForAll`.

## 5. "supplyAsync without an executor is fine for blocking calls"

**Why the intuition fails.** The common pool has `cores - 1` threads and is shared by parallel streams and
every library in the JVM. Blocking it with HTTP or DB calls stalls everything.

**Fix.** Use one bounded executor per dependency (a bulkhead (عزل الموارد كحواجز السفينة لمنع انتشار العطل)), or virtual threads (خيوط افتراضية خفيفة تديرها JVM) for blocking I/O on
Java 21. Code: `M05CommonPoolForBlocking`.

## 6. "thenApply and thenCompose are interchangeable"

**Why the intuition fails.** `thenApply(a -> charge(a))` where `charge` returns a future produces
`CF<CF<String>>`. The outer future is done as soon as the inner one *exists*.

**Fix.** Same rule as `map` vs `flatMap`: if the function returns a future, use `thenCompose`.
Code: `M06ThenApplyVsThenCompose`.

---

## Hard topics, made simple

- **A CF is a promise, not a task.** It is a result holder that anyone can complete (`complete`,
  `completeExceptionally`). The work that produces the value is separate, which is why cancel doesn't
  reach it.
- **Error flow.** A failure skips every `thenApply`/`thenAccept`/`thenCompose` until it reaches
  `exceptionally`/`handle`/`whenComplete`. `handle` sees both outcomes and can recover. `whenComplete`
  observes but passes the original outcome on.
- **Timeouts (مهلة زمنية قصوى) that actually help.** `orTimeout(d)` fails the *waiting*. Pair it with an HTTP-client timeout
  (which stops the socket) and a retry (إعادة المحاولة) budget, so you don't pile up abandoned calls.

## Module takeaway

For every stage, know **which thread runs it, what it receives on failure and whether it really stops
anything**. Pass executors explicitly, unwrap exceptions, and compose with `thenCompose`.
