package com.notification.common.exception;

// Temporary provider error (SMTP/SMS/Push) that should be retried by Kafka
public class ExternalProviderTimeoutException extends RuntimeException {

    public ExternalProviderTimeoutException(final String message) {
        super(message);
    }

    public ExternalProviderTimeoutException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
