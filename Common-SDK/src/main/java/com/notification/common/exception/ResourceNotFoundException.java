package com.notification.common.exception;

public class ResourceNotFoundException extends RuntimeException implements AbstractException {

    private final Integer statusCode;

    public ResourceNotFoundException(final String message) {
        super(message);
        this.statusCode = null;
    }

    public ResourceNotFoundException(final String message, final Integer statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    @Override
    public Integer getStatusCode() {
        return statusCode;
    }

    @Override
    public String getErrorMessage() {
        return getMessage();
    }
}
