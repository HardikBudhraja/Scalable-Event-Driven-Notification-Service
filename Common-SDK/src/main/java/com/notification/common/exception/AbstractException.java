package com.notification.common.exception;

// Boxed Integer allows null when no custom HTTP status code is set
public interface AbstractException {

    Integer getStatusCode();

    String getErrorMessage();
}
