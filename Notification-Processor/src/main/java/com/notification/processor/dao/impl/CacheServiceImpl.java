package com.notification.processor.dao.impl;

import static com.notification.common.constants.ApplicationConstants.TEMPLATES_REDIS_PREFIX;

import java.time.Duration;
import java.util.Optional;

import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.notification.processor.dao.interfaces.CacheService;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class CacheServiceImpl implements CacheService {

    private static final Duration CACHE_TTL = Duration.ofHours(1);

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public <T> Optional<T> getById(final String tenantId, final String id, Class<T> value){
        return get(tenantId, "BY_ID".concat(id) , value);
    }

    @Override
    public <T> Optional<T> getByName(final String tenantId, final String name, Class<T> value){
        return get(tenantId, "BY_NAME".concat(name) , value);
    }

    @Override
    public <T> void putById(final String tenantId, final String id, T value){
        put(tenantId, "BY_ID".concat(id) , value);
    }

    @Override
    public <T> void putByName(final String tenantId, final String name, T value){
        put(tenantId, "BY_NAME".concat(name) , value);
    }

    @Override
    public void deleteById(final String tenantId, final String id){
        delete(tenantId, "BY_ID".concat(id));
    }

    @Override
    public void deleteByName(final String tenantId, final String name){
        delete(tenantId, "BY_NAME".concat(name));
    }

    private String getTenantCacheKey(final String tenantId){
        return TEMPLATES_REDIS_PREFIX.concat(tenantId);
    }

    private <T> Optional<T> get(final String tenantId, final String hashKey, Class<T> c){
        HashOperations<String, String, String> ops = redisTemplate.opsForHash();
        String json = ops.get(getTenantCacheKey(tenantId), hashKey);
        return Optional.ofNullable(json).map(value -> objectMapper.readValue(value, c));
    }

    private <T> void put(final String tenantId, final String hashKey, T template){
        String json = objectMapper.writeValueAsString(template);
        String tenantKey = getTenantCacheKey(tenantId);
        redisTemplate.opsForHash().put(tenantKey, hashKey, json);
        redisTemplate.expire(tenantKey, CACHE_TTL);
    }

    private void delete(final String tenantId, final String hashKey){
        redisTemplate.opsForHash().delete(getTenantCacheKey(tenantId), hashKey);
    }
}
