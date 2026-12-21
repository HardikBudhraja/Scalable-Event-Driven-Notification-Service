package com.channel.worker.providers.impl;

import org.springframework.stereotype.Component;

import com.channel.worker.providers.interfaces.ChannelProvider;

import com.notification.common.exception.ValidationException;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;
import com.notification.common.utils.CommonUtils;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class SmsChannelProvider implements ChannelProvider {

    @Override
    public NotificationType supportedChannel() {
        return NotificationType.SMS;
    }

    @Override
    public void send(final NotificationEvent event) {
        if (CommonUtils.isEmpty(event.recipient())) {
            throw new ValidationException("Missing phone recipient for notificationId=" + event.notificationId());
        }
        log.info("[SMS-MOCK] Sent SMS to={} notificationId={} body={}",
                event.recipient(), event.notificationId(), event.renderedMessage());
    }
}
