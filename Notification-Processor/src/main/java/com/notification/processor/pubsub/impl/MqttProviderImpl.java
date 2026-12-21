package com.notification.processor.pubsub.impl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.notification.processor.pubsub.interfaces.MqttProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service 
@RequiredArgsConstructor 
@ConditionalOnProperty(value = "messaging.providers.mqtt.enabled", havingValue = "true")
public class MqttProviderImpl implements MqttProvider{
	
	@Override
	public boolean sendNotification(String topic, String message) {
		log.info("Sending notification using Mqtt for topic : {}", topic);
		return false;
	}

}
