package com.notification.processor;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.slf4j.MDC;

import com.notification.common.exception.ValidationException;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.IngestTopicDTO;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;
import com.notification.common.models.UserPreferenceDTO;
import com.notification.processor.config.ApplicationProperties;
import com.notification.processor.dao.interfaces.TemplateDao;
import com.notification.processor.dao.interfaces.UserPreferenceReader;
import com.notification.processor.models.entity.Template;
import com.notification.processor.pubsub.publisher.GenericPublisher;
import com.notification.processor.services.impl.IngestServiceImpl;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class IngestServiceImplTests {

    private TemplateDao templateDao;
    private UserPreferenceReader userPreferenceReader;
    private GenericPublisher genericPublisher;
    private ObjectMapper objectMapper;
    private ApplicationProperties properties;
    private Clock fixedClock;
    private IngestServiceImpl ingestService;

    @BeforeEach
    void setUp() {
        templateDao = Mockito.mock(TemplateDao.class);
        userPreferenceReader = Mockito.mock(UserPreferenceReader.class);
        genericPublisher = Mockito.mock(GenericPublisher.class);
        objectMapper = JsonMapper.builder().build();
        fixedClock = Clock.fixed(Instant.parse("2026-12-20T14:00:00Z"), ZoneOffset.UTC);

        properties = new ApplicationProperties();
        properties.setEmailTopic("notification-email");
        properties.setSmsTopic("notification-sms");
        properties.setPushTopic("notification-push");
        properties.setWebhookTopic("notification-webhook");
        properties.setAuditTopic("notification-audit");

        ingestService = new IngestServiceImpl(
                templateDao, userPreferenceReader, objectMapper, genericPublisher, properties, fixedClock
        );
    }

    @Test
    void processPacketRendersTemplateRoutesToChannelAndEmitsRoutedAudit() {
        UUID tenantId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();

        Template template = new Template();
        template.setId(templateId);
        template.setTenantId(tenantId);
        template.setName("otp");
        template.setMessageTemplate("Hi {name}, your payment is {amount}.");

        when(userPreferenceReader.getPreference(tenantId, "user-1"))
                .thenReturn(UserPreferenceDTO.defaultEnabled(tenantId, "user-1"));
        when(templateDao.findByTenantIdAndId(tenantId.toString(), templateId.toString()))
                .thenReturn(Optional.of(template));

        IngestTopicDTO dto = new IngestTopicDTO();
        dto.setRequestId("req-proc-1");
        dto.setTenantId(tenantId);
        dto.setUserId("user-1");
        dto.setRecipient("hardik@example.com");
        dto.setSubject("Receipt");
        dto.setReceivedAt(System.currentTimeMillis());
        dto.setTemplateId(templateId.toString());
        dto.setNotificationType(NotificationType.EMAIL);
        dto.setDynamicVariables(Map.of("name", "Hardik", "amount", "$50"));

        ingestService.processPacket(objectMapper.writeValueAsString(dto));

        ArgumentCaptor<NotificationEvent> eventCaptor = ArgumentCaptor.forClass(NotificationEvent.class);
        verify(genericPublisher).sendData(eq("notification-email"), eventCaptor.capture());
        assertThat(eventCaptor.getValue().renderedMessage()).isEqualTo("Hi Hardik, your payment is $50.");
        assertThat(eventCaptor.getValue().userId()).isEqualTo("user-1");
        assertThat(eventCaptor.getValue().recipient()).isEqualTo("hardik@example.com");

        ArgumentCaptor<AuditEvent> auditCaptor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(genericPublisher).sendDataToAudit(auditCaptor.capture());
        assertThat(auditCaptor.getValue().stage()).isEqualTo(AuditStage.ROUTED);
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void optedOutChannelSkipsRoutingAndEmitsPreferenceSkippedAudit() {
        UUID tenantId = UUID.randomUUID();
        when(userPreferenceReader.getPreference(tenantId, "user-2"))
                .thenReturn(new UserPreferenceDTO(tenantId, "user-2", false, true, true, true, null, null, "UTC"));

        IngestTopicDTO dto = new IngestTopicDTO();
        dto.setRequestId("req-optout-1");
        dto.setTenantId(tenantId);
        dto.setUserId("user-2");
        dto.setTemplateId("tpl-1");
        dto.setNotificationType(NotificationType.EMAIL);

        ingestService.processPacket(objectMapper.writeValueAsString(dto));

        verify(templateDao, never()).findByTenantIdAndId(any(), any());
        verify(genericPublisher, never()).sendData(any(), any());
        ArgumentCaptor<AuditEvent> auditCaptor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(genericPublisher).sendDataToAudit(auditCaptor.capture());
        assertThat(auditCaptor.getValue().stage()).isEqualTo(AuditStage.PREFERENCE_SKIPPED);
        assertThat(auditCaptor.getValue().details()).contains("opted out");
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void quietHoursSkipsRoutingAndEmitsPreferenceSkippedAudit() {
        UUID tenantId = UUID.randomUUID();
        // fixedClock is 14:00 UTC, inside the 13:00-16:00 quiet window
        when(userPreferenceReader.getPreference(tenantId, "user-3"))
                .thenReturn(new UserPreferenceDTO(tenantId, "user-3", true, true, true, true, "13:00", "16:00", "UTC"));

        IngestTopicDTO dto = new IngestTopicDTO();
        dto.setRequestId("req-quiet-1");
        dto.setTenantId(tenantId);
        dto.setUserId("user-3");
        dto.setTemplateId("tpl-1");
        dto.setNotificationType(NotificationType.SMS);

        ingestService.processPacket(objectMapper.writeValueAsString(dto));

        verify(templateDao, never()).findByTenantIdAndId(any(), any());
        verify(genericPublisher, never()).sendData(any(), any());
        ArgumentCaptor<AuditEvent> auditCaptor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(genericPublisher).sendDataToAudit(auditCaptor.capture());
        assertThat(auditCaptor.getValue().stage()).isEqualTo(AuditStage.PREFERENCE_SKIPPED);
        assertThat(auditCaptor.getValue().details()).contains("quiet hours");
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void missingTemplateEmitsFailedAuditAndClearsMdc() {
        UUID tenantId = UUID.randomUUID();
        String templateId = UUID.randomUUID().toString();
        when(templateDao.findByTenantIdAndId(tenantId.toString(), templateId)).thenReturn(Optional.empty());

        IngestTopicDTO dto = new IngestTopicDTO();
        dto.setRequestId("req-missing-1");
        dto.setTenantId(tenantId);
        dto.setTemplateId(templateId);
        dto.setNotificationType(NotificationType.SMS);
        dto.setDynamicVariables(Map.of("code", "1234"));

        String packet = objectMapper.writeValueAsString(dto);

        assertThatThrownBy(() -> ingestService.processPacket(packet))
                .isInstanceOf(ValidationException.class);

        verify(genericPublisher, never()).sendData(any(), any());
        ArgumentCaptor<AuditEvent> auditCaptor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(genericPublisher).sendDataToAudit(auditCaptor.capture());
        assertThat(auditCaptor.getValue().stage()).isEqualTo(AuditStage.FAILED);
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void missingDynamicVariableEmitsFailedAuditAndClearsMdc() {
        UUID tenantId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();

        Template template = new Template();
        template.setId(templateId);
        template.setTenantId(tenantId);
        template.setMessageTemplate("Code is {otp}");

        when(templateDao.findByTenantIdAndId(tenantId.toString(), templateId.toString()))
                .thenReturn(Optional.of(template));

        IngestTopicDTO dto = new IngestTopicDTO();
        dto.setRequestId("req-var-1");
        dto.setTenantId(tenantId);
        dto.setTemplateId(templateId.toString());
        dto.setNotificationType(NotificationType.PUSH);
        dto.setDynamicVariables(Map.of());

        String packet = objectMapper.writeValueAsString(dto);

        assertThatThrownBy(() -> ingestService.processPacket(packet))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("otp");

        verify(genericPublisher, never()).sendData(any(), any());
        ArgumentCaptor<AuditEvent> auditCaptor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(genericPublisher).sendDataToAudit(auditCaptor.capture());
        assertThat(auditCaptor.getValue().stage()).isEqualTo(AuditStage.FAILED);
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }
}
