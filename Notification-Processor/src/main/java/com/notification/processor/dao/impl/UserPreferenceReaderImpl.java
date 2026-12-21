package com.notification.processor.dao.impl;

import static com.notification.common.constants.ApplicationConstants.PREFS_REDIS_PREFIX;

import java.time.Duration;
import java.util.UUID;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import com.notification.common.models.UserPreferenceDTO;
import com.notification.processor.dao.interfaces.UserPreferenceReader;
import com.notification.processor.dao.repository.UserPreferenceRepository;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class UserPreferenceReaderImpl implements UserPreferenceReader {

    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private final RedisTemplate<String, String> redisTemplate;
    private final UserPreferenceRepository userPreferenceRepository;
    private final ObjectMapper objectMapper;

    @Override
    public UserPreferenceDTO getPreference(final UUID tenantId, final String userId) {
        String key = PREFS_REDIS_PREFIX + tenantId + ":" + userId;
        String cached = redisTemplate.opsForValue().get(key);
        if (cached != null) {
            return objectMapper.readValue(cached, UserPreferenceDTO.class);
        }

        return userPreferenceRepository.findByTenantIdAndUserId(tenantId, userId)
                .map(entity -> {
                    UserPreferenceDTO dto = entity.toDto();
                    redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(dto), CACHE_TTL);
                    return dto;
                })
                .orElseGet(() -> UserPreferenceDTO.defaultEnabled(tenantId, userId));
    }
}
