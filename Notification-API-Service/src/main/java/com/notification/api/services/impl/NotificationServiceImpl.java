package com.notification.api.services.impl;

import static com.notification.common.constants.ErrorConstants.TEMPLATE_NOT_FOUND_ERROR;
import static com.notification.common.utils.CommonUtils.getCurrentTenantId;
import static com.notification.common.utils.CommonUtils.getCurrentTimeInMillis;
import static com.notification.common.utils.CommonUtils.getCurrentTraceId;
import static com.notification.common.utils.CommonUtils.isNotEmpty;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.notification.api.dao.interfaces.TemplateDao;
import com.notification.api.idempotency.interfaces.IdempotencyService;
import com.notification.api.models.entity.Template;
import com.notification.api.models.request.SendNotificationRequest;
import com.notification.api.pubsub.publisher.GenericPublisher;
import com.notification.api.services.interfaces.NotificationService;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.IngestTopicDTO;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    private final TemplateDao templateDao;
    private final GenericPublisher genericPublisher;
    private final IdempotencyService idempotencyService;

    @Override
    public boolean sendNotification(final SendNotificationRequest notificationRequest, final String idempotencyKey) {
        String tenantId = getCurrentTenantId();
        String traceId = getCurrentTraceId();

        Optional<String> existingRequestId = idempotencyService.tryAcquireOrGetExisting(
                tenantId, idempotencyKey, traceId
        );
        if (existingRequestId.isPresent()) {
            log.info("Duplicate request skipped via Idempotency-Key={} originalRequestId={}",
                    idempotencyKey, existingRequestId.get());
            return false;
        }

        try {
            Optional<Template> template = templateDao.findByTenantIdAndId(tenantId, notificationRequest.getTemplateId());
            if (template.isEmpty()) {
                throw new ValidationException(TEMPLATE_NOT_FOUND_ERROR, HttpStatus.BAD_REQUEST.value());
            }

            template.ifPresent(t -> {
                Map<String, String> templateVars = t.getVariables() != null ? t.getVariables() : Map.of();
                Map<String, Object> requestDynamicVariables = notificationRequest.getDynamicVariables() != null
                        ? notificationRequest.getDynamicVariables()
                        : Map.of();
                if (templateVars.size() != requestDynamicVariables.size()
                        || templateVars.values().stream().anyMatch(v -> !requestDynamicVariables.containsKey(v))) {
                    throw new ValidationException("Invalid Dynamic Variables");
                }
            });

            IngestTopicDTO ingestTopicDTO = new IngestTopicDTO();
            ingestTopicDTO.setRequestId(traceId);
            ingestTopicDTO.setTenantId(UUID.fromString(tenantId));
            ingestTopicDTO.setUserId(notificationRequest.getUserId());
            ingestTopicDTO.setReceivedAt(getCurrentTimeInMillis());
            ingestTopicDTO.setTemplateId(notificationRequest.getTemplateId());
            ingestTopicDTO.setRecipient(notificationRequest.getRecipient());
            ingestTopicDTO.setSubject(notificationRequest.getSubject());
            ingestTopicDTO.setDynamicVariables(notificationRequest.getDynamicVariables());
            ingestTopicDTO.setNotificationType(notificationRequest.getNotificationType());

            genericPublisher.sendDataToIngest(ingestTopicDTO);
            return true;
        } catch (RuntimeException ex) {
            // Free the key on failure so the caller can retry with the same Idempotency-Key
            if (isNotEmpty(idempotencyKey)) {
                idempotencyService.release(tenantId, idempotencyKey);
            }
            throw ex;
        }
    }
}
