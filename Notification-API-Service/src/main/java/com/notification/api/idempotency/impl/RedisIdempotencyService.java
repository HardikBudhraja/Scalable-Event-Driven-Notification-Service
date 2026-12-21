package com.notification.api.idempotency.impl;

import static com.notification.common.constants.ApplicationConstants.IDEM_API_REDIS_PREFIX;

import java.time.Duration;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.notification.api.idempotency.interfaces.IdempotencyService;
import com.notification.common.utils.CommonUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RedisIdempotencyService implements IdempotencyService {

    static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final RedisTemplate<String, String> redisTemplate;
    private final boolean failOpen;

    public RedisIdempotencyService(
            final RedisTemplate<String, String> redisTemplate,
            @Value("${idempotency.fail-open:true}") final boolean failOpen
    ) {
        this.redisTemplate = redisTemplate;
        this.failOpen = failOpen;
    }

    @Override
    public Optional<String> tryAcquireOrGetExisting(
            final String tenantId,
            final String idempotencyKey,
            final String requestId
    ) {
        if (CommonUtils.isEmpty(idempotencyKey)) {
            return Optional.empty();
        }
        String redisKey = buildKey(tenantId, idempotencyKey);
        String claimValue = CommonUtils.isNotEmpty(requestId) ? requestId : CommonUtils.generateUUID().toString();
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(redisKey, claimValue, IDEMPOTENCY_TTL);
            if (Boolean.TRUE.equals(acquired)) {
                return Optional.empty();
            }
            String existingId = redisTemplate.opsForValue().get(redisKey);
            return Optional.of(existingId != null ? existingId : claimValue);
        } catch (Exception ex) {
            if (failOpen) {
                log.warn("Redis idempotency check failed for key={}; failing open", redisKey, ex);
                return Optional.empty();
            }
            throw ex;
        }
    }

    @Override
    public void release(final String tenantId, final String idempotencyKey) {
        if (CommonUtils.isEmpty(idempotencyKey)) {
            return;
        }
        try {
            redisTemplate.delete(buildKey(tenantId, idempotencyKey));
        } catch (Exception ex) {
            log.warn("Failed to release idempotency key for tenantId={}", tenantId, ex);
        }
    }

    private String buildKey(final String tenantId, final String idempotencyKey) {
        return IDEM_API_REDIS_PREFIX + tenantId + ":" + idempotencyKey.trim();
    }
}
