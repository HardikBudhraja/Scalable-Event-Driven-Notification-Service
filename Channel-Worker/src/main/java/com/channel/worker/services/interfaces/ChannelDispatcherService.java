package com.channel.worker.services.interfaces;

import com.notification.common.models.NotificationType;

public interface ChannelDispatcherService {

    void dispatch(String rawPayload, NotificationType expectedChannel);
}
