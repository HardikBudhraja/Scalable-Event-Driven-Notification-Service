package com.channel.worker.consumer;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.channel.worker.services.interfaces.ChannelDispatcherService;
import com.notification.common.models.NotificationType;

import lombok.RequiredArgsConstructor;

// Listeners can be toggled individually via properties for single-channel scaling
@Component
@RequiredArgsConstructor
public class ChannelKafkaListeners {

    private final ChannelDispatcherService dispatcherService;

    @ConditionalOnProperty(value = "worker.channels.email.enabled", havingValue = "true", matchIfMissing = true)
    @KafkaListener(topics = "${kafka.email.topic:notification-email}", groupId = "email-worker-group")
    public void onEmailMessage(final String payload) {
        dispatcherService.dispatch(payload, NotificationType.EMAIL);
    }

    @ConditionalOnProperty(value = "worker.channels.sms.enabled", havingValue = "true", matchIfMissing = true)
    @KafkaListener(topics = "${kafka.sms.topic:notification-sms}", groupId = "sms-worker-group")
    public void onSmsMessage(final String payload) {
        dispatcherService.dispatch(payload, NotificationType.SMS);
    }

    @ConditionalOnProperty(value = "worker.channels.push.enabled", havingValue = "true", matchIfMissing = true)
    @KafkaListener(topics = "${kafka.push.topic:notification-push}", groupId = "push-worker-group")
    public void onPushMessage(final String payload) {
        dispatcherService.dispatch(payload, NotificationType.PUSH);
    }
}
