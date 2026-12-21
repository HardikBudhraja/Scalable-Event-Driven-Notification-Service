package com.notification.processor.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import com.notification.common.models.NotificationType;

import lombok.Data;

@Configuration
@Data
public class ApplicationProperties {

    @Value("${kafka.audit.topic:notification-audit}")
    private String auditTopic;

    @Value("${kafka.ingest.topic:notification-ingest}")
    private String ingestTopic;

    @Value("${kafka.email.topic:notification-email}")
    private String emailTopic;

    @Value("${kafka.sms.topic:notification-sms}")
    private String smsTopic;

    @Value("${kafka.push.topic:notification-push}")
    private String pushTopic;

    @Value("${kafka.webhook.topic:notification-webhook}")
    private String webhookTopic;

    @Value("${spring.mongodb.uri}")
    private String mongoUrl;

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapKafkaServers;

    public String resolveChannelTopic(final NotificationType type) {
        if (type == null) {
            throw new IllegalArgumentException("NotificationType cannot be null");
        }
        return switch (type) {
            case EMAIL -> emailTopic;
            case SMS -> smsTopic;
            case PUSH -> pushTopic;
            case WEBHOOK -> webhookTopic;
        };
    }
}
