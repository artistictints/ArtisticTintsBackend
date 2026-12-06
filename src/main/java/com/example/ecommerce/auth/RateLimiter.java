package com.example.ecommerce.auth;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * Small in-memory fixed-window rate limiter.
 *
 * <p>Buckets live only in the running process. They are never persisted, and
 * stale buckets are pruned opportunistically so an abandoned attempt does not
 * keep memory forever.</p>
 */
@Component
public class RateLimiter {
    private static final long CLEANUP_EVERY = 1_024L;
    private static final long STALE_AFTER_MILLIS = 60L * 60L * 1_000L;

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong operations = new AtomicLong();

    /**
     * Counts one attempt against {@code key} and throws when the limit is spent.
     */
    public void check(String key, int limit, Duration window) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Rate limit must be positive");
        }
        long now = System.currentTimeMillis();
        long windowMillis = Math.max(1L, window.toMillis());

        Bucket bucket = buckets.computeIfAbsent(key, ignored -> new Bucket(now));
        long retryAfterSeconds;

        synchronized (bucket) {
            if (now - bucket.windowStart >= windowMillis) {
                bucket.windowStart = now;
                bucket.count = 0;
            }
            bucket.expiresAt = bucket.windowStart + windowMillis;
            if (bucket.count >= limit) {
                long remainingMillis = bucket.expiresAt - now;
                retryAfterSeconds = Math.max(1L, (remainingMillis + 999L) / 1_000L);
                throw new RateLimitExceededException(retryAfterSeconds);
            }
            bucket.count++;
        }

        if (operations.incrementAndGet() % CLEANUP_EVERY == 0L) {
            prune(now);
        }
    }

    private void prune(long now) {
        buckets.entrySet().removeIf(entry -> {
            Bucket bucket = entry.getValue();
            synchronized (bucket) {
                return now - bucket.expiresAt > STALE_AFTER_MILLIS;
            }
        });
    }

    private static final class Bucket {
        private long windowStart;
        private long expiresAt;
        private int count;

        private Bucket(long windowStart) {
            this.windowStart = windowStart;
            this.expiresAt = windowStart;
        }
    }
}
