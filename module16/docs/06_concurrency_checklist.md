# 06 - Concurrency checklist for live coding

Before you say "done", walk this list aloud:
1. **Shared mutable (قابل للتغيير بعد الإنشاء) state** - where is it? Who writes it? Every write path goes through one lock / CAS / concurrent structure.
2. **Compound actions** - any get-then-put, check-then-act, read-modify-write? Replace with `compute/merge/putIfAbsent` or hold the lock across both.
3. **Lock scope** - critical sections (المقطع الحرج الذي يحميه القفل) short; no I/O, no callbacks, no `join()` inside.
4. **Lock order** - more than one lock? Global ordering (by id) or `tryLock` with back-off.
5. **Visibility** - plain fields read by other threads need `volatile`, a lock, or an atomic.
6. **Invariants (ثابت يجب أن يبقى صحيحاً دائماً) under failure** - exception in the middle of a transfer leaves balances consistent?
7. **Interruption** - blocking calls handle `InterruptedException` by restoring the flag or propagating.
8. **Thread pools (مجموعة خيوط يُعاد استخدامها)** - bounded queue, named threads, rejection policy, graceful shutdown (إيقاف منظم بعد إنهاء العمل الجاري).
9. **Tests** - N threads, latch to start together, latch/`await` with timeout (مهلة زمنية قصوى) to finish, assert exact totals; no sleeps.
10. **Say what you would use in production** - `ConcurrentHashMap`, `LongAdder`, Caffeine, Resilience4j, DB constraints, idempotency keys (مفتاح عدم التكرار: يضمن تنفيذ الطلب مرة واحدة).

Phrases that score: "this is a check-then-act, so I'll use computeIfAbsent"; "I'm ordering locks by account id to prevent deadlock (جمود متبادل: كل خيط ينتظر قفلاً يملكه الآخر)"; "I inject the clock so the test is deterministic (حتمي: النتيجة والترتيب نفسهما في كل تشغيل)"; "money is BigDecimal with explicit scale".
