package com.example.ecommerce.auth;

/**
 * Thrown when a caller exceeds the allowed number of attempts in a time window.
 * The retry-after value lets the API return a useful wait time without leaking
 * any verification details.
 */
public class RateLimitExceededException extends RuntimeException {
    private final long retryAfterSeconds;

    public RateLimitExceededException(long retryAfterSeconds) {
        super("Too many attempts. Please try again later.");
        this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }

    public long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
