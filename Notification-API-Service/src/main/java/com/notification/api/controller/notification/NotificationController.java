package com.notification.api.controller.notification;

import static com.notification.common.constants.ApplicationConstants.IDEMPOTENCY_KEY;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.notification.api.models.request.SendNotificationRequest;
import com.notification.api.services.interfaces.NotificationService;
import com.notification.common.models.ApiResponse;
import com.notification.common.web.ResponseHandler;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/notification")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final ResponseHandler responseHandler;

    @PostMapping
    public ResponseEntity<ApiResponse<String>> sendNotification(
            @RequestHeader(value = IDEMPOTENCY_KEY, required = false) final String idempotencyKey,
            @Valid @RequestBody final SendNotificationRequest notificationRequest
    ) {
        boolean accepted = notificationService.sendNotification(notificationRequest, idempotencyKey);
        String message = accepted
                ? "Notification sent successfully"
                : "Duplicate request ignored (already accepted)";
        return responseHandler.ok(message);
    }
}
