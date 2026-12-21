package com.notification.api.ratelimit.impl;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.notification.api.ratelimit.RateLimitDecision;
import com.notification.api.ratelimit.interfaces.RateLimiterService;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.distributed.ExpirationAfterWriteStrategy;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

// Connects lazily on first check so startup and unit tests do not require a live Redis instance
@Slf4j
@Service
public class Bucket4jRedisRateLimiterService implements RateLimiterService {

    private final String redisHost;
    private final int redisPort;
    private final long capacity;
    private final long refillTokens;
    private final long refillPeriodSeconds;
    private final boolean failOpen;

    private volatile RedisClient redisClient;
    private volatile StatefulRedisConnection<String, byte[]> connection;
    private volatile ProxyManager<String> proxyManager;

    public Bucket4jRedisRateLimiterService(
            @Value("${spring.data.redis.host:${spring.redis.host:localhost}}") final String redisHost,
            @Value("${spring.data.redis.port:${spring.redis.port:6379}}") final int redisPort,
            @Value("${rate-limit.capacity:20}") final long capacity,
            @Value("${rate-limit.refill-tokens:20}") final long refillTokens,
            @Value("${rate-limit.refill-period-seconds:60}") final long refillPeriodSeconds,
            @Value("${rate-limit.fail-open:true}") final boolean failOpen
    ) {
        this.redisHost = redisHost;
        this.redisPort = redisPort;
        this.capacity = capacity;
        this.refillTokens = refillTokens;
        this.refillPeriodSeconds = refillPeriodSeconds;
        this.failOpen = failOpen;
    }

    @Override
    public RateLimitDecision tryConsume(final String bucketKey) {
        try {
            ProxyManager<String> manager = getOrInitProxyManager();
            Supplier<BucketConfiguration> configSupplier = () -> BucketConfiguration.builder()
                    .addLimit(Bandwidth.builder()
                            .capacity(capacity)
                            .refillGreedy(refillTokens, Duration.ofSeconds(refillPeriodSeconds))
                            .build())
                    .build();

            Bucket bucket = manager.builder().build(bucketKey, configSupplier);
            ConsumptionProbe probe = bucket.tryConsumeAndReturnRemaining(1);
            if (probe.isConsumed()) {
                return new RateLimitDecision(true, probe.getRemainingTokens(), 0L);
            }
            long retryAfter = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1);
            return new RateLimitDecision(false, 0L, retryAfter);
        } catch (Exception ex) {
            if (failOpen) {
                log.warn("Rate limiter Redis error for key={}; failing open", bucketKey, ex);
                return new RateLimitDecision(true, capacity, 0L);
            }
            throw ex;
        }
    }

    private ProxyManager<String> getOrInitProxyManager() {
        if (proxyManager != null) {
            return proxyManager;
        }
        synchronized (this) {
            if (proxyManager == null) {
                RedisURI uri = RedisURI.builder().withHost(redisHost).withPort(redisPort).build();
                this.redisClient = RedisClient.create(uri);
                this.connection = redisClient.connect(RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE));
                this.proxyManager = LettuceBasedProxyManager.builderFor(connection)
                        .withExpirationStrategy(
                                ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(
                                        Duration.ofSeconds(Math.max(refillPeriodSeconds * 2, 60))
                                )
                        )
                        .build();
            }
        }
        return proxyManager;
    }

    @PreDestroy
    public void shutdown() {
        if (connection != null) {
            connection.close();
        }
        if (redisClient != null) {
            redisClient.shutdown();
        }
    }
}
