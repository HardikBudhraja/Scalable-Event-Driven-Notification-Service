package com.notification.processor.pubsub.primary;

public interface GenericProvider {

    boolean sendNotification(String topic, String message);
    
}
