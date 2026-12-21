package com.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.notification.api.dao.repository.UserPreferenceRepository;
import com.notification.api.models.entity.UserPreference;
import com.notification.api.models.request.UserPreferenceRequest;
import com.notification.api.services.impl.UserPreferenceServiceImpl;
import com.notification.common.context.NotificationContext;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.UserPreferenceDTO;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class UserPreferenceServiceTests {

    private UserPreferenceRepository repository;
    private RedisTemplate<String, String> redisTemplate;
    private ValueOperations<String, String> valueOps;
    private ObjectMapper objectMapper;
    private UserPreferenceServiceImpl service;
    private UUID tenantId;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        repository = Mockito.mock(UserPreferenceRepository.class);
        redisTemplate = Mockito.mock(RedisTemplate.class);
        valueOps = Mockito.mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        objectMapper = JsonMapper.builder().build();

        service = new UserPreferenceServiceImpl(repository, redisTemplate, objectMapper);
        tenantId = UUID.randomUUID();
        NotificationContextHolder.setContext(new NotificationContext(tenantId.toString(), false));
    }

    @AfterEach
    void tearDown() {
        NotificationContextHolder.clearContext();
    }

    @Test
    void getPreferenceReturnsCachedValueWithoutHittingMongo() {
        UserPreferenceDTO cachedDto = new UserPreferenceDTO(
                tenantId, "u-1", false, true, true, true, "22:00", "07:00", "Asia/Kolkata"
        );
        when(valueOps.get("prefs:" + tenantId + ":u-1"))
                .thenReturn(objectMapper.writeValueAsString(cachedDto));

        UserPreferenceDTO result = service.getPreference("u-1");

        assertThat(result.emailEnabled()).isFalse();
        assertThat(result.timezone()).isEqualTo("Asia/Kolkata");
        verify(repository, never()).findByTenantIdAndUserId(any(), any());
    }

    @Test
    void getPreferenceFallsBackToMongoAndCachesWith15mTtl() {
        UserPreference entity = new UserPreference();
        entity.setId(UUID.randomUUID());
        entity.setTenantId(tenantId);
        entity.setUserId("u-2");
        entity.setSmsEnabled(false);

        when(valueOps.get("prefs:" + tenantId + ":u-2")).thenReturn(null);
        when(repository.findByTenantIdAndUserId(tenantId, "u-2")).thenReturn(Optional.of(entity));

        UserPreferenceDTO result = service.getPreference("u-2");

        assertThat(result.smsEnabled()).isFalse();
        verify(valueOps).set(eq("prefs:" + tenantId + ":u-2"), any(), eq(Duration.ofMinutes(15)));
    }

    @Test
    void upsertRejectsInvalidTimezoneOrUnpairedQuietHours() {
        UserPreferenceRequest badZone = new UserPreferenceRequest();
        badZone.setTimezone("Mars/Olympus");
        assertThatThrownBy(() -> service.upsertPreference("u-3", badZone))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Invalid timezone");

        UserPreferenceRequest unpaired = new UserPreferenceRequest();
        unpaired.setQuietHoursStart("22:00");
        assertThatThrownBy(() -> service.upsertPreference("u-3", unpaired))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("quietHoursStart");
    }
}
