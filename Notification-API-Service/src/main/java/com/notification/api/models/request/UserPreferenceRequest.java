package com.notification.api.models.request;

import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UserPreferenceRequest {

    private Boolean emailEnabled = Boolean.TRUE;
    private Boolean smsEnabled = Boolean.TRUE;
    private Boolean pushEnabled = Boolean.TRUE;
    private Boolean webhookEnabled = Boolean.TRUE;

    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "quietHoursStart must be in HH:mm 24-hour format")
    private String quietHoursStart;

    @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "quietHoursEnd must be in HH:mm 24-hour format")
    private String quietHoursEnd;

    private String timezone = "UTC";
}
