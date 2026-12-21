package com.notification.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Configuration 
@Data 
public class ApplicationProperties {

    @Value("${kafka.audit.topic:notification-audit}")
    private String auditTopic;

    @Value("${kafka.ingest.topic:notification-ingest}")
    private String ingestTopic;

    @Value("${spring.mongodb.uri:mongodb://root:root@localhost:27017/notification-service?authSource=admin}")
    private String mongoUrl;

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapKafkaServers;
}
