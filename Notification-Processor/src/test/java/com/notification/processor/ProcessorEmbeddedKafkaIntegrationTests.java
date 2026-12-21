package com.notification.processor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.IngestTopicDTO;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;
import com.notification.common.models.UserPreferenceDTO;
import com.notification.processor.dao.interfaces.TemplateDao;
import com.notification.processor.dao.interfaces.UserPreferenceReader;
import com.notification.processor.models.entity.Template;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "bootstrap.connection-validation.enabled=false",
        "spring.mongodb.auto-index-creation=false",
        "notification.kafka.retry.initial-interval-ms=20",
        "notification.kafka.retry.max-retries=2",
        "logging.structured.format.console="
})
@EmbeddedKafka(
        partitions = 1,
        topics = {
                "notification-ingest",
                "notification-ingest.dlq",
                "notification-email",
                "notification-audit"
        }
)
class ProcessorEmbeddedKafkaIntegrationTests {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    private TemplateDao templateDao;

    @MockitoBean
    private UserPreferenceReader userPreferenceReader;

    @Test
    void processesValidIngestAndDeadLettersInvalidIngest() throws Exception {
        UUID tenantId = UUID.randomUUID();
        UUID templateId = UUID.randomUUID();

        Template template = new Template();
        template.setId(templateId);
        template.setTenantId(tenantId);
        template.setMessageTemplate("Welcome {user}!");

        when(userPreferenceReader.getPreference(tenantId, "user-1"))
                .thenReturn(UserPreferenceDTO.defaultEnabled(tenantId, "user-1"));
        when(templateDao.findByTenantIdAndId(tenantId.toString(), templateId.toString()))
                .thenReturn(Optional.of(template));
        when(templateDao.findByTenantIdAndId(tenantId.toString(), "missing-tpl"))
                .thenReturn(Optional.empty());

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(
                embeddedKafka, "proc-verifier-" + UUID.randomUUID(), true);
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (Consumer<String, String> consumer =
                     new DefaultKafkaConsumerFactory<String, String>(consumerProps).createConsumer()) {
            consumer.subscribe(List.of("notification-email", "notification-audit"));

            // Valid ingest event
            IngestTopicDTO valid = new IngestTopicDTO();
            valid.setRequestId("req-int-ok");
            valid.setTenantId(tenantId);
            valid.setUserId("user-1");
            valid.setRecipient("hardik@example.com");
            valid.setSubject("Welcome");
            valid.setTemplateId(templateId.toString());
            valid.setNotificationType(NotificationType.EMAIL);
            valid.setDynamicVariables(Map.of("user", "Hardik"));
            kafkaTemplate.send("notification-ingest", "user-1", objectMapper.writeValueAsString(valid)).get();

            // Missing template should skip retries and go straight to DLQ + audit
            IngestTopicDTO invalid = new IngestTopicDTO();
            invalid.setRequestId("req-int-bad");
            invalid.setTenantId(tenantId);
            invalid.setTemplateId("missing-tpl");
            invalid.setNotificationType(NotificationType.EMAIL);
            invalid.setDynamicVariables(Map.of());
            kafkaTemplate.send("notification-ingest", "user-2", objectMapper.writeValueAsString(invalid)).get();

            boolean sawEmail = false;
            boolean sawRoutedAudit = false;
            boolean sawDeadLetterAudit = false;

            long deadline = System.currentTimeMillis() + 12_000;
            while (System.currentTimeMillis() < deadline && !(sawEmail && sawRoutedAudit && sawDeadLetterAudit)) {
                for (ConsumerRecord<String, String> rec : consumer.poll(Duration.ofMillis(250))) {
                    if ("notification-email".equals(rec.topic())) {
                        NotificationEvent evt = objectMapper.readValue(rec.value(), NotificationEvent.class);
                        if ("req-int-ok".equals(evt.requestId()) && "Welcome Hardik!".equals(evt.renderedMessage())) {
                            sawEmail = true;
                        }
                    } else if ("notification-audit".equals(rec.topic())) {
                        AuditEvent audit = objectMapper.readValue(rec.value(), AuditEvent.class);
                        if ("req-int-ok".equals(audit.requestId()) && audit.stage() == AuditStage.ROUTED) {
                            sawRoutedAudit = true;
                        }
                        if ("req-int-bad".equals(audit.requestId()) && audit.stage() == AuditStage.DEAD_LETTERED) {
                            sawDeadLetterAudit = true;
                        }
                    }
                }
            }

            assertThat(sawEmail).isTrue();
            assertThat(sawRoutedAudit).isTrue();
            assertThat(sawDeadLetterAudit).isTrue();
        }
    }
}
