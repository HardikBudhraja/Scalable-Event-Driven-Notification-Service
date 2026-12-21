package com.notification.api.services.impl;

import static com.notification.common.constants.ApplicationConstants.PREFS_REDIS_PREFIX;
import static com.notification.common.utils.CommonUtils.generateUUID;
import static com.notification.common.utils.CommonUtils.getCurrentTenantId;
import static com.notification.common.utils.CommonUtils.isEmpty;

import java.time.Duration;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.notification.api.dao.repository.UserPreferenceRepository;
import com.notification.api.models.entity.UserPreference;
import com.notification.api.models.request.UserPreferenceRequest;
import com.notification.api.services.interfaces.UserPreferenceService;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.UserPreferenceDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserPreferenceServiceImpl implements UserPreferenceService {

    static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private final UserPreferenceRepository userPreferenceRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public UserPreferenceDTO upsertPreference(final String userId, final UserPreferenceRequest request) {
        if (isEmpty(userId)) {
            throw new ValidationException("userId is required", HttpStatus.BAD_REQUEST.value());
        }
        validateQuietHoursAndTimezone(request);

        UUID tenantId = UUID.fromString(getCurrentTenantId());
        UserPreference entity = userPreferenceRepository
                .findByTenantIdAndUserId(tenantId, userId.trim())
                .orElseGet(() -> {
                    UserPreference created = new UserPreference();
                    created.setId(generateUUID());
                    created.setTenantId(tenantId);
                    created.setUserId(userId.trim());
                    created.entityCreated();
                    return created;
                });

        entity.setEmailEnabled(Boolean.TRUE.equals(request.getEmailEnabled()));
        entity.setSmsEnabled(Boolean.TRUE.equals(request.getSmsEnabled()));
        entity.setPushEnabled(Boolean.TRUE.equals(request.getPushEnabled()));
        entity.setWebhookEnabled(Boolean.TRUE.equals(request.getWebhookEnabled()));
        entity.setQuietHoursStart(normalizeBlank(request.getQuietHoursStart()));
        entity.setQuietHoursEnd(normalizeBlank(request.getQuietHoursEnd()));
        entity.setTimezone(isEmpty(request.getTimezone()) ? "UTC" : request.getTimezone().trim());
        entity.entityUpdated();

        UserPreference saved = userPreferenceRepository.save(entity);
        UserPreferenceDTO dto = saved.toDto();
        cachePreference(dto);
        return dto;
    }

    @Override
    public UserPreferenceDTO getPreference(final String userId) {
        if (isEmpty(userId)) {
            throw new ValidationException("userId is required", HttpStatus.BAD_REQUEST.value());
        }
        UUID tenantId = UUID.fromString(getCurrentTenantId());
        String normalizedUserId = userId.trim();
        String cacheKey = buildCacheKey(tenantId, normalizedUserId);

        String cached = redisTemplate.opsForValue().get(cacheKey);
        if (cached != null) {
            return objectMapper.readValue(cached, UserPreferenceDTO.class);
        }

        return userPreferenceRepository.findByTenantIdAndUserId(tenantId, normalizedUserId)
                .map(entity -> {
                    UserPreferenceDTO dto = entity.toDto();
                    cachePreference(dto);
                    return dto;
                })
                .orElseGet(() -> UserPreferenceDTO.defaultEnabled(tenantId, normalizedUserId));
    }

    private void cachePreference(final UserPreferenceDTO dto) {
        String key = buildCacheKey(dto.tenantId(), dto.userId());
        String json = objectMapper.writeValueAsString(dto);
        redisTemplate.opsForValue().set(key, json, CACHE_TTL);
    }

    private String buildCacheKey(final UUID tenantId, final String userId) {
        return PREFS_REDIS_PREFIX + tenantId + ":" + userId;
    }

    private void validateQuietHoursAndTimezone(final UserPreferenceRequest request) {
        boolean hasStart = !isEmpty(request.getQuietHoursStart());
        boolean hasEnd = !isEmpty(request.getQuietHoursEnd());
        if (hasStart != hasEnd) {
            throw new ValidationException(
                    "Both quietHoursStart and quietHoursEnd must be provided together",
                    HttpStatus.BAD_REQUEST.value()
            );
        }
        if (!isEmpty(request.getTimezone())) {
            try {
                ZoneId.of(request.getTimezone().trim());
            } catch (Exception ex) {
                throw new ValidationException(
                        "Invalid timezone: " + request.getTimezone(),
                        HttpStatus.BAD_REQUEST.value()
                );
            }
        }
    }

    private String normalizeBlank(final String value) {
        return isEmpty(value) ? null : value.trim();
    }
}
