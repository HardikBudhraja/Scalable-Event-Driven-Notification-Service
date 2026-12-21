package com.channel.worker.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import lombok.Data;

@Data
@Configuration
public class WorkerProperties {

    @Value("${kafka.audit.topic:notification-audit}")
    private String auditTopic;

    @Value("${worker.email.from:noreply@notification-service.local}")
    private String emailFrom;
}
