package com.notification.processor.pubsub.impl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.notification.processor.pubsub.interfaces.RabbitMqProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service 
@RequiredArgsConstructor 
@Slf4j 
@ConditionalOnProperty(value = "messaging.providers.rabbitmq.enabled", havingValue = "true")
public class RabbitMqProviderImpl implements RabbitMqProvider{
    
    @Override
	public boolean sendNotification(String topic, String message) {
		log.info("Sending Notification using RabbitMq for Topic : {} for message: {}", topic, message );
        return false;
	}

}
