package com.channel.worker;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import com.channel.worker.config.WorkerProperties;
import com.channel.worker.idempotency.interfaces.WorkerIdempotencyService;
import com.channel.worker.providers.impl.EmailChannelProvider;
import com.channel.worker.providers.impl.PushChannelProvider;
import com.channel.worker.providers.impl.SmsChannelProvider;
import com.channel.worker.services.impl.ChannelDispatcherServiceImpl;
import com.channel.worker.services.interfaces.ChannelDispatcherService;
import com.notification.common.exception.ExternalProviderTimeoutException;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class ChannelDispatcherServiceTests {

    private JavaMailSender mailSender;
    private KafkaTemplate<String, String> kafkaTemplate;
    private WorkerIdempotencyService idempotencyService;
    private ObjectMapper objectMapper;
    private ChannelDispatcherService dispatcher;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        mailSender = Mockito.mock(JavaMailSender.class);
        kafkaTemplate = Mockito.mock(KafkaTemplate.class);
        idempotencyService = Mockito.mock(WorkerIdempotencyService.class);
        when(idempotencyService.tryClaim(any(), any())).thenReturn(true);
        objectMapper = JsonMapper.builder().build();

        WorkerProperties props = new WorkerProperties();
        props.setAuditTopic("notification-audit");
        props.setEmailFrom("noreply@notification-service.local");

        dispatcher = new ChannelDispatcherServiceImpl(
                List.of(
                        new EmailChannelProvider(mailSender, props),
                        new SmsChannelProvider(),
                        new PushChannelProvider()
                ),
                kafkaTemplate,
                objectMapper,
                props,
                idempotencyService
        );
    }

    @Test
    void emailEventSendsViaMailSenderAndEmitsSentAudit() {
        NotificationEvent event = new NotificationEvent(
                "evt-1", "notif-1", "req-email-1", UUID.randomUUID(), "user-1",
                NotificationType.EMAIL, "tpl-1", "hardik@example.com", "OTP Alert",
                "Your OTP is 1234", Map.of(), Instant.now()
        );

        dispatcher.dispatch(objectMapper.writeValueAsString(event), NotificationType.EMAIL);

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        assertThat(mailCaptor.getValue().getTo()).containsExactly("hardik@example.com");
        assertThat(mailCaptor.getValue().getText()).isEqualTo("Your OTP is 1234");

        ArgumentCaptor<String> auditJson = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("notification-audit"), eq("notif-1"), auditJson.capture());
        AuditEvent audit = objectMapper.readValue(auditJson.getValue(), AuditEvent.class);
        assertThat(audit.stage()).isEqualTo(AuditStage.SENT);
        assertThat(audit.requestId()).isEqualTo("req-email-1");
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void smsAndPushEventsDispatchAndEmitSentAudit() {
        NotificationEvent sms = new NotificationEvent(
                "evt-2", "notif-2", "req-sms-1", UUID.randomUUID(), "user-2",
                NotificationType.SMS, "tpl-1", "+919999999999", null,
                "SMS Body", Map.of(), Instant.now()
        );
        dispatcher.dispatch(objectMapper.writeValueAsString(sms), NotificationType.SMS);

        NotificationEvent push = new NotificationEvent(
                "evt-3", "notif-3", "req-push-1", UUID.randomUUID(), "user-3",
                NotificationType.PUSH, "tpl-1", "fcm-token-xyz", "Promo",
                "Push Body", Map.of(), Instant.now()
        );
        dispatcher.dispatch(objectMapper.writeValueAsString(push), NotificationType.PUSH);

        verify(kafkaTemplate).send(eq("notification-audit"), eq("notif-2"), any());
        verify(kafkaTemplate).send(eq("notification-audit"), eq("notif-3"), any());
    }

    @Test
    void duplicateDeliveryIsSkippedWithoutSendingOrAuditing() {
        when(idempotencyService.tryClaim("notif-dup", NotificationType.EMAIL)).thenReturn(false);

        NotificationEvent event = new NotificationEvent(
                "evt-dup", "notif-dup", "req-dup", UUID.randomUUID(), "user-1",
                NotificationType.EMAIL, "tpl-1", "hardik@example.com", "OTP",
                "Body", Map.of(), Instant.now()
        );

        dispatcher.dispatch(objectMapper.writeValueAsString(event), NotificationType.EMAIL);

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
        verify(kafkaTemplate, never()).send(any(), any(), any());
        verify(idempotencyService, never()).release(any(), any());
    }

    @Test
    void retryableFailureReleasesIdempotencyLockSoRetryCanRun() {
        doThrow(new MailSendException("SMTP timeout")).when(mailSender).send(any(SimpleMailMessage.class));

        NotificationEvent event = new NotificationEvent(
                "evt-retry", "notif-retry", "req-retry", UUID.randomUUID(), "user-1",
                NotificationType.EMAIL, "tpl-1", "hardik@example.com", "OTP",
                "Body", Map.of(), Instant.now()
        );
        String json = objectMapper.writeValueAsString(event);

        assertThatThrownBy(() -> dispatcher.dispatch(json, NotificationType.EMAIL))
                .isInstanceOf(ExternalProviderTimeoutException.class);

        verify(idempotencyService).release("notif-retry", NotificationType.EMAIL);
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void invalidRecipientEmitsFailedAuditThrowsValidationExceptionAndClearsMdc() {
        NotificationEvent badEmail = new NotificationEvent(
                "evt-4", "notif-4", "req-bad-1", UUID.randomUUID(), "user-4",
                NotificationType.EMAIL, "tpl-1", "not-an-email", "Hi",
                "Body", Map.of(), Instant.now()
        );
        String json = objectMapper.writeValueAsString(badEmail);

        assertThatThrownBy(() -> dispatcher.dispatch(json, NotificationType.EMAIL))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Invalid email recipient");

        verify(idempotencyService).release("notif-4", NotificationType.EMAIL);
        ArgumentCaptor<String> auditJson = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("notification-audit"), eq("notif-4"), auditJson.capture());
        AuditEvent audit = objectMapper.readValue(auditJson.getValue(), AuditEvent.class);
        assertThat(audit.stage()).isEqualTo(AuditStage.FAILED);
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }
}
