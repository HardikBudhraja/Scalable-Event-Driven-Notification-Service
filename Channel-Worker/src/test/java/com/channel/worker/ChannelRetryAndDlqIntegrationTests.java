package com.channel.worker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "notification.kafka.retry.initial-interval-ms=20",
        "notification.kafka.retry.multiplier=1.5",
        "notification.kafka.retry.max-retries=3",
        "worker.channels.sms.enabled=false",
        "worker.channels.push.enabled=false",
        "management.health.mail.enabled=false",
        "logging.structured.format.console="
})
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "notification-email",
                "notification-email.dlq",
                "notification-sms.dlq",
                "notification-push.dlq",
                "notification-audit"
        }
)
class ChannelRetryAndDlqIntegrationTests {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void nonRetryableSkipsRetriesAndRetryableRetriesThreeTimesBeforeDeadLetter() throws Exception {
        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(
                embeddedKafka, "test-audit-verifier-" + UUID.randomUUID(), true);
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (Consumer<String, String> auditConsumer =
                     new DefaultKafkaConsumerFactory<String, String>(consumerProps).createConsumer()) {
            auditConsumer.subscribe(List.of("notification-audit"));

            // Non-retryable ValidationException should go straight to .dlq without retries
            NotificationEvent invalidEvent = new NotificationEvent(
                    "evt-bad", "notif-bad-1", "req-bad-1", UUID.randomUUID(), "u-1",
                    NotificationType.EMAIL, "tpl-1", "invalid-email", "Test",
                    "Hello", Map.of(), Instant.now()
            );
            kafkaTemplate.send("notification-email", "notif-bad-1", objectMapper.writeValueAsString(invalidEvent)).get();

            // Wait until DEAD_LETTERED arrives for notif-bad-1
            boolean sawBadDeadLetter = awaitDeadLetterAudit(auditConsumer, "notif-bad-1");
            assertThat(sawBadDeadLetter).isTrue();
            verify(mailSender, never()).send(any(SimpleMailMessage.class));

            // Retryable mail failure should run 1 initial attempt plus 3 retries before going to .dlq
            doThrow(new MailSendException("SMTP connection timed out"))
                    .when(mailSender).send(any(SimpleMailMessage.class));

            NotificationEvent timeoutEvent = new NotificationEvent(
                    "evt-timeout", "notif-timeout-1", "req-timeout-1", UUID.randomUUID(), "u-2",
                    NotificationType.EMAIL, "tpl-1", "user@example.com", "Test",
                    "Hello", Map.of(), Instant.now()
            );
            kafkaTemplate.send("notification-email", "notif-timeout-1", objectMapper.writeValueAsString(timeoutEvent)).get();

            verify(mailSender, timeout(10_000).times(4)).send(any(SimpleMailMessage.class));
            boolean sawTimeoutDeadLetter = awaitDeadLetterAudit(auditConsumer, "notif-timeout-1");
            assertThat(sawTimeoutDeadLetter).isTrue();
        }
    }

    private boolean awaitDeadLetterAudit(final Consumer<String, String> consumer, final String notificationId) {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            var records = consumer.poll(Duration.ofMillis(250));
            for (ConsumerRecord<String, String> record : records) {
                AuditEvent audit = objectMapper.readValue(record.value(), AuditEvent.class);
                if (notificationId.equals(audit.notificationId()) && audit.stage() == AuditStage.DEAD_LETTERED) {
                    return true;
                }
            }
        }
        return false;
    }
}
