package com.notification.common.models;

import lombok.Getter;

@Getter
public enum NotificationType {

    SMS("SMS"),
    EMAIL("EMAIL"),
    PUSH("PUSH"),
    WEBHOOK("WEBHOOK");

    private final String value;

    NotificationType(final String value) {
        this.value = value;
    }
}
