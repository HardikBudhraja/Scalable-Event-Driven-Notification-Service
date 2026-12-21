package com.notification.common.models;

public enum AuditStage {
    ACCEPTED,
    RATE_LIMITED,
    PREFERENCE_SKIPPED,
    ROUTED,
    SENT,
    DELIVERED,
    RETRYING,
    FAILED,
    DEAD_LETTERED
}
