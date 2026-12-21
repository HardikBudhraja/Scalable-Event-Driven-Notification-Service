package com.notification.common.models;

import java.util.Map;
import java.util.UUID;

import lombok.Data;

@Data
public class IngestTopicDTO {

    private String requestId;
    private UUID tenantId;
    private String userId;
    private Long receivedAt;
    private String templateId;
    private String recipient;
    private String subject;
    private Map<String, Object> dynamicVariables;
    private NotificationType notificationType;
}
