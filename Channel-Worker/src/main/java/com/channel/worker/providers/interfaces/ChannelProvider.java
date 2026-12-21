package com.channel.worker.providers.interfaces;

import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;

public interface ChannelProvider {

    NotificationType supportedChannel();

    void send(NotificationEvent event);
}
