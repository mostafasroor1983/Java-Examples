package com.revolut.interview.p04_ratelimiter;

/**
 * Per-key rate limiter (محدّد المعدل: يحد عدد الطلبات المسموحة في فترة زمنية). Implementations must be thread-safe (آمن عند الاستخدام من عدة خيوط معاً):
 * {@link #allow} is called concurrently for the same key. See the fixed-window (نافذة زمنية ثابتة تبدأ من جديد كل فترة), sliding-window (نافذة منزلقة تتحرك مع الزمن) and token-bucket
 * (دلو الرموز) implementations.
 */
public interface RateLimiter {
    /** @return true if the request identified by key is allowed now. */
    boolean allow(String key);
}
