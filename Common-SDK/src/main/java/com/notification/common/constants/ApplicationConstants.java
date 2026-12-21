package com.notification.common.constants;

public final class ApplicationConstants {

    private ApplicationConstants() {
    }

    public static final String X_TENANT_ID = "x-tenant-id";
    public static final String X_REQUEST_ID = "x-request-id";
    public static final String X_CORRELATION_ID = "X-Correlation-ID";
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String TEMPLATES_REDIS_PREFIX = "templates:";
    public static final String PREFS_REDIS_PREFIX = "prefs:";
    public static final String IDEM_API_REDIS_PREFIX = "idem:api:";
    public static final String IDEM_WORKER_REDIS_PREFIX = "idem:worker:";
}
