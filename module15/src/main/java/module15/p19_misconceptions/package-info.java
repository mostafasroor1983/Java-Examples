/**
 * Common misconceptions behind classic concurrency interview problems (idempotency (عدم التكرار: إعادة التنفيذ لا تغيّر النتيجة), LRU, rate limiting (تحديد المعدل: حد لعدد الطلبات في فترة),
 * outbox (صندوق صادر: تُحفظ الرسالة مع البيانات في المعاملة نفسها ثم تُرسل), retries (إعادة المحاولة), per-key ordering) as BAD/GOOD pairs, proved by {@code MisconceptionsTest}.
 * Explanations: {@code docs/misconceptions.md}.
 */
package module15.p19_misconceptions;
