package com.notification.api.pubsub.primary;

public interface GenericProvider {

    boolean sendNotification(String topic, String message);

    default boolean sendNotification(String topic, String key, String message) {
        return sendNotification(topic, message);
    }
}
