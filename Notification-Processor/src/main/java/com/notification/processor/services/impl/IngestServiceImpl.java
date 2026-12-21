package com.notification.processor.services.impl;

import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static com.notification.common.constants.ErrorConstants.TEMPLATE_NOT_FOUND_ERROR;

import java.time.Clock;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.notification.common.exception.ValidationException;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.IngestTopicDTO;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.UserPreferenceDTO;
import com.notification.common.utils.CommonUtils;
import com.notification.processor.config.ApplicationProperties;
import com.notification.processor.dao.interfaces.TemplateDao;
import com.notification.processor.dao.interfaces.UserPreferenceReader;
import com.notification.processor.models.entity.Template;
import com.notification.processor.pubsub.publisher.GenericPublisher;
import com.notification.processor.services.interfaces.IngestService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class IngestServiceImpl implements IngestService {

    private static final String SERVICE_NAME = "Notification-Processor";

    private final TemplateDao templateDao;
    private final UserPreferenceReader userPreferenceReader;
    private final ObjectMapper objectMapper;
    private final GenericPublisher genericPublisher;
    private final ApplicationProperties applicationProperties;
    private final Clock clock;

    @Override
    public void processPacket(final String packet) {
        IngestTopicDTO ingest = objectMapper.readValue(packet, IngestTopicDTO.class);
        String requestId = CommonUtils.isNotEmpty(ingest.getRequestId())
                ? ingest.getRequestId()
                : UUID.randomUUID().toString();
        String notificationId = requestId;

        MDC.put(X_REQUEST_ID, requestId);
        try {
            validateIngestPayload(ingest);

            if (CommonUtils.isNotEmpty(ingest.getUserId())) {
                String skipReason = evaluateSkipReason(ingest);
                if (skipReason != null) {
                    genericPublisher.sendDataToAudit(AuditEvent.of(
                            notificationId,
                            requestId,
                            ingest.getTenantId(),
                            ingest.getUserId(),
                            ingest.getNotificationType(),
                            AuditStage.PREFERENCE_SKIPPED,
                            SERVICE_NAME,
                            skipReason
                    ));
                    log.info("Skipped notificationId={} userId={} reason={}",
                            notificationId, ingest.getUserId(), skipReason);
                    return;
                }
            }

            Template template = templateDao
                    .findByTenantIdAndId(ingest.getTenantId().toString(), ingest.getTemplateId())
                    .orElseThrow(() -> new ValidationException(TEMPLATE_NOT_FOUND_ERROR, HttpStatus.NOT_FOUND.value()));

            String renderedMessage = CommonUtils.renderTemplate(
                    template.getMessageTemplate(),
                    ingest.getDynamicVariables()
            );

            NotificationEvent channelEvent = NotificationEvent.fromIngest(ingest, notificationId, renderedMessage);
            String targetTopic = applicationProperties.resolveChannelTopic(ingest.getNotificationType());

            genericPublisher.sendData(targetTopic, channelEvent);
            genericPublisher.sendDataToAudit(AuditEvent.of(
                    notificationId,
                    requestId,
                    ingest.getTenantId(),
                    ingest.getUserId(),
                    ingest.getNotificationType(),
                    AuditStage.ROUTED,
                    SERVICE_NAME,
                    "Routed notification to topic " + targetTopic
            ));

            log.info("Processed notificationId={} templateId={} -> topic={}",
                    notificationId, ingest.getTemplateId(), targetTopic);
        } catch (RuntimeException ex) {
            emitFailureAuditSafely(ingest, notificationId, requestId, ex);
            throw ex;
        } finally {
            MDC.remove(X_REQUEST_ID);
        }
    }

    private String evaluateSkipReason(final IngestTopicDTO ingest) {
        UserPreferenceDTO prefs = userPreferenceReader.getPreference(ingest.getTenantId(), ingest.getUserId());
        if (!prefs.isChannelEnabled(ingest.getNotificationType())) {
            return "User opted out of channel " + ingest.getNotificationType();
        }
        if (prefs.isInQuietHours(clock)) {
            return "Suppressed during user quiet hours (" + prefs.quietHoursStart() + "-" + prefs.quietHoursEnd() + ")";
        }
        return null;
    }

    private void validateIngestPayload(final IngestTopicDTO ingest) {
        if (ingest.getTenantId() == null || CommonUtils.isEmpty(ingest.getTemplateId())
                || ingest.getNotificationType() == null) {
            throw new ValidationException("Invalid ingest payload: tenantId, templateId, and notificationType are required");
        }
    }

    private void emitFailureAuditSafely(
            final IngestTopicDTO ingest,
            final String notificationId,
            final String requestId,
            final RuntimeException ex
    ) {
        try {
            genericPublisher.sendDataToAudit(AuditEvent.failure(
                    notificationId,
                    requestId,
                    ingest.getTenantId(),
                    ingest.getUserId(),
                    ingest.getNotificationType(),
                    AuditStage.FAILED,
                    SERVICE_NAME,
                    "Failed during processor enrichment/routing",
                    ex.getMessage()
            ));
        } catch (Exception auditEx) {
            log.error("Failed to emit failure AuditEvent for notificationId={}", notificationId, auditEx);
        }
    }
}
