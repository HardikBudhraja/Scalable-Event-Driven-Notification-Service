package com.notification.common.constants;

public final class ErrorConstants {

    private ErrorConstants() {
    }

    public static final String TEMPLATE_ALREADY_EXISTS_ERROR = "Template already exists";
    public static final String TEMPLATE_NOT_FOUND_ERROR = "Template not found";
    public static final String TEMPLATE_ID_IS_REQUIRED = "Template ID is required";
    public static final String TEMPLATE_VARIABLE_ERROR = "Variables are either empty or exceeding the size of 20";
    public static final String TEMPLATE_NAME_ERROR = "Template Name length should be upto a size of 100";
    public static final String TEMPLATE_MESSAGE_ERROR = "Template Message length should be upto a size of 1000";
    public static final String NOTIFICATION_TYPE_ERROR = "Notification Type is required";
    public static final String NOTIFICATION_VARIABLE_ERROR = "Dynamic Variable is required";
}
