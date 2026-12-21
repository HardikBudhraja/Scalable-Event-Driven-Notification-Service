package com.channel.worker.idempotency.impl;

import static com.notification.common.constants.ApplicationConstants.IDEM_WORKER_REDIS_PREFIX;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import com.channel.worker.idempotency.interfaces.WorkerIdempotencyService;
import com.notification.common.models.NotificationType;
import com.notification.common.utils.CommonUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class RedisWorkerIdempotencyService implements WorkerIdempotencyService {

    static final Duration DEDUP_TTL = Duration.ofHours(24);

    private final StringRedisTemplate redisTemplate;
    private final boolean failOpen;

    public RedisWorkerIdempotencyService(
            final StringRedisTemplate redisTemplate,
            @Value("${idempotency.fail-open:true}") final boolean failOpen
    ) {
        this.redisTemplate = redisTemplate;
        this.failOpen = failOpen;
    }

    @Override
    public boolean tryClaim(final String notificationId, final NotificationType channel) {
        if (CommonUtils.isEmpty(notificationId) || channel == null) {
            return true;
        }
        String key = buildKey(notificationId, channel);
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, "1", DEDUP_TTL);
            return Boolean.TRUE.equals(acquired);
        } catch (Exception ex) {
            if (failOpen) {
                log.warn("Worker Redis deduplication error for key={}; failing open", key, ex);
                return true;
            }
            throw ex;
        }
    }

    @Override
    public void release(final String notificationId, final NotificationType channel) {
        if (CommonUtils.isEmpty(notificationId) || channel == null) {
            return;
        }
        try {
            redisTemplate.delete(buildKey(notificationId, channel));
        } catch (Exception ex) {
            log.warn("Failed to release worker deduplication key notificationId={} channel={}",
                    notificationId, channel, ex);
        }
    }

    private String buildKey(final String notificationId, final NotificationType channel) {
        return IDEM_WORKER_REDIS_PREFIX + notificationId + ":" + channel.name();
    }
}
