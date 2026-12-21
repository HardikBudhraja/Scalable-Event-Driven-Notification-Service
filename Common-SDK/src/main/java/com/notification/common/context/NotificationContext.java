package com.notification.common.context;

public record NotificationContext(String tenantId, boolean ignoreTenantIdInjection) {
}
