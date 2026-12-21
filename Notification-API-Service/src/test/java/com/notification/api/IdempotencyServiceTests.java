package com.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import com.notification.api.dao.interfaces.TemplateDao;
import com.notification.api.idempotency.impl.RedisIdempotencyService;
import com.notification.api.models.entity.Template;
import com.notification.api.models.request.SendNotificationRequest;
import com.notification.api.pubsub.publisher.GenericPublisher;
import com.notification.api.services.impl.NotificationServiceImpl;
import com.notification.common.constants.ApplicationConstants;
import com.notification.common.context.NotificationContext;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.NotificationType;

class IdempotencyServiceTests {

    private RedisTemplate<String, String> redisTemplate;
    private ValueOperations<String, String> valueOps;
    private TemplateDao templateDao;
    private GenericPublisher genericPublisher;
    private NotificationServiceImpl notificationService;
    private UUID tenantId;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        redisTemplate = Mockito.mock(RedisTemplate.class);
        valueOps = Mockito.mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        templateDao = Mockito.mock(TemplateDao.class);
        genericPublisher = Mockito.mock(GenericPublisher.class);

        RedisIdempotencyService idempotencyService = new RedisIdempotencyService(redisTemplate, true);
        notificationService = new NotificationServiceImpl(templateDao, genericPublisher, idempotencyService);

        tenantId = UUID.randomUUID();
        NotificationContextHolder.setContext(new NotificationContext(tenantId.toString(), false));
        MDC.put(ApplicationConstants.X_REQUEST_ID, "trace-idem-1");
    }

    @AfterEach
    void tearDown() {
        NotificationContextHolder.clearContext();
        MDC.clear();
    }

    @Test
    void duplicateIdempotencyKeySkipsSecondKafkaPublish() {
        String key = "idem:api:" + tenantId + ":order-99";
        when(valueOps.setIfAbsent(eq(key), eq("trace-idem-1"), eq(Duration.ofHours(24))))
                .thenReturn(true)
                .thenReturn(false);
        when(valueOps.get(key)).thenReturn("trace-idem-1");

        Template template = new Template();
        template.setId(UUID.randomUUID());
        template.setTenantId(tenantId);
        template.setVariables(Map.of("name", "name"));
        when(templateDao.findByTenantIdAndId(tenantId.toString(), "tpl-1")).thenReturn(Optional.of(template));

        SendNotificationRequest req = new SendNotificationRequest();
        req.setTemplateId("tpl-1");
        req.setNotificationType(NotificationType.EMAIL);
        req.setDynamicVariables(Map.of("name", "Hardik"));

        assertThat(notificationService.sendNotification(req, "order-99")).isTrue();
        assertThat(notificationService.sendNotification(req, "order-99")).isFalse();

        verify(genericPublisher, Mockito.times(1)).sendDataToIngest(any());
    }

    @Test
    void failedSendReleasesIdempotencyKeySoRetryCanProceed() {
        String key = "idem:api:" + tenantId + ":order-fail";
        when(valueOps.setIfAbsent(eq(key), eq("trace-idem-1"), eq(Duration.ofHours(24))))
                .thenReturn(true);
        when(templateDao.findByTenantIdAndId(tenantId.toString(), "missing-tpl")).thenReturn(Optional.empty());

        SendNotificationRequest req = new SendNotificationRequest();
        req.setTemplateId("missing-tpl");
        req.setNotificationType(NotificationType.EMAIL);
        req.setDynamicVariables(Map.of("name", "Hardik"));

        assertThatThrownBy(() -> notificationService.sendNotification(req, "order-fail"))
                .isInstanceOf(ValidationException.class);

        verify(redisTemplate).delete(key);
        verify(genericPublisher, never()).sendDataToIngest(any());
    }
}
