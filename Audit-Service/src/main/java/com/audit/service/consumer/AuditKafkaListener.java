package com.audit.service.consumer;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;

import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.audit.service.services.interfaces.AuditService;
import com.notification.common.models.AuditEvent;
import com.notification.common.utils.CommonUtils;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
public class AuditKafkaListener {

    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = "${kafka.audit.topic:notification-audit}", groupId = "audit-service-group")
    public void onAuditMessage(final String payload) {
        AuditEvent event = objectMapper.readValue(payload, AuditEvent.class);
        if (CommonUtils.isNotEmpty(event.requestId())) {
            MDC.put(X_REQUEST_ID, event.requestId());
        }
        try {
            auditService.recordEvent(event);
        } finally {
            MDC.remove(X_REQUEST_ID);
        }
    }
}
