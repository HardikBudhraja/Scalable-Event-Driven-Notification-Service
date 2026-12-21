package com.notification.processor.pubsub.publisher;

public interface GenericPublisher {

    void sendNotification(String topic, String message);

    void sendData(String topic, Object object);

    void sendDataToIngest(Object object);

    void sendDataToAudit(Object object);
}
