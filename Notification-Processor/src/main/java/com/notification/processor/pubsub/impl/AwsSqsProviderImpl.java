package com.notification.processor.pubsub.impl;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.notification.processor.pubsub.interfaces.AwsSqsProvider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j 
@Service 
@RequiredArgsConstructor 
@ConditionalOnProperty(value = "messaging.providers.aws.enabled", havingValue = "true")
public class AwsSqsProviderImpl implements AwsSqsProvider{
	
	@Override
	public boolean sendNotification(String topic, String message) {
		log.info("Sending notification using AWS SQS provider for topic : {}", topic);
		return false;
	}

}
