package com.notification.processor.pubsub.subscriber;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import com.notification.common.kafka.DeadLetterHandlerSupport;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class IngestDlqListener {

    private static final String SERVICE_NAME = "Notification-Processor";

    private final DeadLetterHandlerSupport deadLetterHandlerSupport;

    @KafkaListener(topics = "${kafka.ingest.topic:notification-ingest}.dlq", groupId = "ingest-dlq-group")
    public void onDeadLetter(
            final String payload,
            @Header(KafkaHeaders.RECEIVED_TOPIC) final String topic,
            @Header(name = KafkaHeaders.DLT_EXCEPTION_MESSAGE, required = false) final String exceptionMessage
    ) {
        deadLetterHandlerSupport.handleDeadLetter(SERVICE_NAME, topic, payload, exceptionMessage);
    }
}
