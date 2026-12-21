package com.notification.processor.pubsub.fallback;

public interface GenericFallbackPublisher {

    boolean sendNotification(String topic, String message);
}
