package com.notification.common.models;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.UUID;

public record UserPreferenceDTO(
        UUID tenantId,
        String userId,
        boolean emailEnabled,
        boolean smsEnabled,
        boolean pushEnabled,
        boolean webhookEnabled,
        String quietHoursStart,
        String quietHoursEnd,
        String timezone
) {

    public static UserPreferenceDTO defaultEnabled(final UUID tenantId, final String userId) {
        return new UserPreferenceDTO(tenantId, userId, true, true, true, true, null, null, "UTC");
    }

    public boolean isChannelEnabled(final NotificationType type) {
        if (type == null) {
            return false;
        }
        return switch (type) {
            case EMAIL -> emailEnabled;
            case SMS -> smsEnabled;
            case PUSH -> pushEnabled;
            case WEBHOOK -> webhookEnabled;
        };
    }

    public boolean isInQuietHours(final Clock clock) {
        if (quietHoursStart == null || quietHoursStart.isBlank()
                || quietHoursEnd == null || quietHoursEnd.isBlank()) {
            return false;
        }
        LocalTime start = LocalTime.parse(quietHoursStart);
        LocalTime end = LocalTime.parse(quietHoursEnd);
        if (start.equals(end)) {
            return false;
        }

        ZoneId zone = (timezone != null && !timezone.isBlank()) ? ZoneId.of(timezone) : ZoneId.of("UTC");
        LocalTime now = ZonedDateTime.now(clock.withZone(zone)).toLocalTime();

        if (start.isBefore(end)) {
            return !now.isBefore(start) && now.isBefore(end);
        }
        // Overnight range like 22:00 to 07:00 crosses midnight
        return !now.isBefore(start) || now.isBefore(end);
    }
}
