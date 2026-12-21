package com.notification.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.notification.common.context.NotificationContext;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.exception.ResourceNotFoundException;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.AbstractEntity;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;
import com.notification.common.models.UserPreferenceDTO;
import com.notification.common.utils.CommonUtils;

class CommonSdkTests {

    @AfterEach
    void cleanupContext() {
        NotificationContextHolder.clearContext();
    }

    @Test
    void extractDynamicVariablesHandlesNullAndPlaceholders() {
        assertThat(CommonUtils.extractDynamicVariables(null)).isEmpty();
        assertThat(CommonUtils.extractDynamicVariables("Hi {first_name}, your OTP is {otp_code}."))
                .isEqualTo(Set.of("first_name", "otp_code"));
    }

    @Test
    void contextHolderTracksAndClearsTenantSafely() {
        assertThat(CommonUtils.getCurrentTenantId()).isNull();

        NotificationContextHolder.setContext(new NotificationContext("tenant-123", false));
        assertThat(CommonUtils.getCurrentTenantId()).isEqualTo("tenant-123");

        NotificationContextHolder.ignoreTenantIdInjection();
        assertThat(NotificationContextHolder.getContext().ignoreTenantIdInjection()).isTrue();

        NotificationContextHolder.clearContext();
        assertThat(CommonUtils.getCurrentTenantId()).isNull();
    }

    @Test
    void exceptionsAllowNullDefaultStatusCodeWithoutUnboxingNpe() {
        ValidationException validation = new ValidationException("bad input");
        ResourceNotFoundException notFound = new ResourceNotFoundException("missing", 404);

        assertThat(validation.getStatusCode()).isNull();
        assertThat(validation.getErrorMessage()).isEqualTo("bad input");
        assertThat(notFound.getStatusCode()).isEqualTo(404);
    }

    @Test
    void abstractEntityInitializesAndUpdatesTimestamps() {
        AbstractEntity entity = new AbstractEntity();
        entity.entityCreated();

        assertThat(entity.getCreatedAt()).isNotNull().isPositive();
        assertThat(entity.getUpdatedAt()).isEqualTo(entity.getCreatedAt());
    }

    @Test
    void auditEventFactoriesPopulateIdsAndTimestamps() {
        var tenantId = CommonUtils.generateUUID();
        AuditEvent routed = AuditEvent.of(
                "notif-1", "req-1", tenantId, "user-1",
                NotificationType.EMAIL, AuditStage.ROUTED, "Notification-Processor", "Routed to email"
        );
        AuditEvent failed = AuditEvent.failure(
                "notif-1", "req-1", tenantId, "user-1",
                NotificationType.EMAIL, AuditStage.FAILED, "Channel-Worker", "SMTP timeout", "Timed out"
        );

        assertThat(routed.eventId()).isNotBlank();
        assertThat(routed.stage()).isEqualTo(AuditStage.ROUTED);
        assertThat(routed.errorMessage()).isNull();
        assertThat(routed.occurredAt()).isNotNull();

        assertThat(failed.stage()).isEqualTo(AuditStage.FAILED);
        assertThat(failed.errorMessage()).isEqualTo("Timed out");
    }

    @Test
    void renderTemplateSubstitutesPlaceholdersSafelyAndRejectsMissingVars() {
        String output = CommonUtils.renderTemplate(
                "Hi {user}, total is {amount}.",
                Map.of("user", "Hardik", "amount", "$25.00")
        );
        assertThat(output).isEqualTo("Hi Hardik, total is $25.00.");

        assertThatThrownBy(() -> CommonUtils.renderTemplate("Hi {user}, code {otp}", Map.of("user", "Hardik")))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("otp");
    }

    @Test
    void userPreferenceEvaluatesChannelOptOutAndOvernightQuietHours() {
        UUID tenantId = CommonUtils.generateUUID();
        UserPreferenceDTO prefs = new UserPreferenceDTO(
                tenantId, "user-42", true, false, true, true,
                "22:00", "07:00", "UTC"
        );

        assertThat(prefs.isChannelEnabled(NotificationType.EMAIL)).isTrue();
        assertThat(prefs.isChannelEnabled(NotificationType.SMS)).isFalse();

        Clock lateNight = Clock.fixed(Instant.parse("2026-12-20T23:30:00Z"), ZoneOffset.UTC);
        Clock earlyMorning = Clock.fixed(Instant.parse("2026-12-20T06:30:00Z"), ZoneOffset.UTC);
        Clock midday = Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneOffset.UTC);

        assertThat(prefs.isInQuietHours(lateNight)).isTrue();
        assertThat(prefs.isInQuietHours(earlyMorning)).isTrue();
        assertThat(prefs.isInQuietHours(midday)).isFalse();
    }
}
