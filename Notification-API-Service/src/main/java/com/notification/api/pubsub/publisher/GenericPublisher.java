package com.notification.api.pubsub.publisher;

public interface GenericPublisher {

    void sendNotification(String topic, String message);

    void sendDataToIngest(Object object);

    void sendDataToAudit(Object object);

}
