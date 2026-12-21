package com.notification.api.ratelimit;

public record RateLimitDecision(
        boolean allowed,
        long remainingTokens,
        long retryAfterSeconds
) {
}
