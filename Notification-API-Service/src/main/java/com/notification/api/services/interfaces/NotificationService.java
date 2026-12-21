package com.notification.api.services.interfaces;

import com.notification.api.models.request.SendNotificationRequest;

public interface NotificationService {

    default void sendNotification(SendNotificationRequest notificationRequest) {
        sendNotification(notificationRequest, null);
    }

    boolean sendNotification(SendNotificationRequest notificationRequest, String idempotencyKey);
}
