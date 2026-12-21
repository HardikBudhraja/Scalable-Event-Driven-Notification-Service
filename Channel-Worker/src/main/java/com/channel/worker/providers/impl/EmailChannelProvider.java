package com.channel.worker.providers.impl;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import com.channel.worker.config.WorkerProperties;
import com.channel.worker.providers.interfaces.ChannelProvider;
import com.notification.common.exception.ExternalProviderTimeoutException;
import com.notification.common.exception.ValidationException;
import com.notification.common.models.NotificationEvent;
import com.notification.common.models.NotificationType;
import com.notification.common.utils.CommonUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailChannelProvider implements ChannelProvider {

    private final JavaMailSender mailSender;
    private final WorkerProperties workerProperties;

    @Override
    public NotificationType supportedChannel() {
        return NotificationType.EMAIL;
    }

    @Override
    public void send(final NotificationEvent event) {
        if (CommonUtils.isEmpty(event.recipient()) || !event.recipient().contains("@")) {
            throw new ValidationException("Invalid email recipient for notificationId=" + event.notificationId());
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(workerProperties.getEmailFrom());
        message.setTo(event.recipient());
        message.setSubject(CommonUtils.isNotEmpty(event.subject()) ? event.subject() : "Notification");
        message.setText(event.renderedMessage());

        try {
            mailSender.send(message);
            log.info("Email dispatched via SMTP to recipient={} notificationId={}",
                    event.recipient(), event.notificationId());
        } catch (MailException ex) {
            throw new ExternalProviderTimeoutException(
                    "SMTP delivery failed for notificationId=" + event.notificationId(), ex);
        }
    }
}
