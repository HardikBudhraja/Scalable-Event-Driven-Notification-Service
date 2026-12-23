package com.notification.api.pubsub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import com.notification.api.config.ApplicationProperties;
import com.notification.api.pubsub.impl.KafkaProviderImpl;
import com.notification.api.pubsub.publisher.GenericPublisherImpl;
import com.notification.common.models.IngestTopicDTO;

import tools.jackson.databind.json.JsonMapper;

class KafkaProviderImplTests {

    @SuppressWarnings("unchecked")
    @Test
    void publishesWithUserIdKeyAndThrowsWhenBrokerFutureFails() {
        KafkaTemplate<String, String> kafkaTemplate = Mockito.mock(KafkaTemplate.class);
        KafkaProviderImpl provider = new KafkaProviderImpl(kafkaTemplate);

        ApplicationProperties props = new ApplicationProperties();
        props.setIngestTopic("notification-ingest");
        props.setAuditTopic("notification-audit");

        GenericPublisherImpl publisher = new GenericPublisherImpl(
                JsonMapper.builder().build(),
                props,
                List.of(provider),
                List.of()
        );

        IngestTopicDTO dto = new IngestTopicDTO();
        dto.setUserId("user-42");

        CompletableFuture<SendResult<String, String>> okFuture = CompletableFuture.completedFuture(null);
        when(kafkaTemplate.send(eq("notification-ingest"), eq("user-42"), any())).thenReturn(okFuture);

        publisher.sendDataToIngest(dto);
        verify(kafkaTemplate).send(eq("notification-ingest"), eq("user-42"), any());

        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("Broker unavailable"));
        when(kafkaTemplate.send(eq("notification-ingest"), eq("user-42"), any())).thenReturn(failedFuture);

        assertThat(provider.sendNotification("notification-ingest", "user-42", "{}")).isFalse();
        assertThatThrownBy(() -> publisher.sendDataToIngest(dto))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("notification-ingest");
    }
}
