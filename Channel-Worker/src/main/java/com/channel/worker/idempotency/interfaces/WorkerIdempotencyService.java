package com.channel.worker.idempotency.interfaces;

import com.notification.common.models.NotificationType;

public interface WorkerIdempotencyService {

    boolean tryClaim(String notificationId, NotificationType channel);

    void release(String notificationId, NotificationType channel);
}
