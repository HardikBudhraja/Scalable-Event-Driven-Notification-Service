package com.notification.api.idempotency.interfaces;

import java.util.Optional;

public interface IdempotencyService {

    Optional<String> tryAcquireOrGetExisting(String tenantId, String idempotencyKey, String requestId);

    void release(String tenantId, String idempotencyKey);
}
