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
public class PushChannelProvider implements ChannelProvider {

    @Override
    public NotificationType supportedChannel() {
        return NotificationType.PUSH;
    }

    @Override
    public void send(final NotificationEvent event) {
        if (CommonUtils.isEmpty(event.recipient())) {
            throw new ValidationException("Missing push device token for notificationId=" + event.notificationId());
        }
        log.info("[PUSH-MOCK] Sent Push token={} notificationId={} title={} body={}",
                event.recipient(), event.notificationId(), event.subject(), event.renderedMessage());
    }
}
