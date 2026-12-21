package com.notification.api.ratelimit.interfaces;

import com.notification.api.ratelimit.RateLimitDecision;

public interface RateLimiterService {

    RateLimitDecision tryConsume(String bucketKey);
}
