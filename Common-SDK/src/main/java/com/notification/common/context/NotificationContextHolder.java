package com.notification.common.context;

// Uses ThreadLocal to store tenant context per request; clear after each request to avoid thread leaks
public final class NotificationContextHolder {

    private static final ThreadLocal<NotificationContext> CONTEXT = new ThreadLocal<>();

    private NotificationContextHolder() {
    }

    public static void setContext(final NotificationContext context) {
        CONTEXT.set(context);
    }

    public static NotificationContext getContext() {
        return CONTEXT.get();
    }

    public static void clearContext() {
        CONTEXT.remove();
    }

    public static void ignoreTenantIdInjection(final boolean ignore) {
        NotificationContext current = CONTEXT.get();
        String tenantId = current != null ? current.tenantId() : null;
        CONTEXT.set(new NotificationContext(tenantId, ignore));
    }

    public static void ignoreTenantIdInjection() {
        ignoreTenantIdInjection(true);
    }
}
