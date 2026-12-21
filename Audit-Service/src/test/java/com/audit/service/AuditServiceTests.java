package com.audit.service;

import static com.notification.common.constants.ApplicationConstants.X_CORRELATION_ID;
import static com.notification.common.constants.ApplicationConstants.X_REQUEST_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.slf4j.MDC;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.audit.service.consumer.AuditKafkaListener;
import com.audit.service.controller.AuditController;
import com.audit.service.dao.repository.NotificationAuditRepository;
import com.audit.service.models.entity.NotificationAudit;
import com.audit.service.models.response.PagedAuditResponse;
import com.audit.service.services.impl.AuditServiceImpl;
import com.notification.common.models.AuditEvent;
import com.notification.common.models.AuditStage;
import com.notification.common.models.NotificationType;
import com.notification.common.web.CorrelationIdFilter;
import com.notification.common.web.ResponseHandler;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

class AuditServiceTests {

    private NotificationAuditRepository repository;
    private MongoTemplate mongoTemplate;
    private AuditServiceImpl auditService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(NotificationAuditRepository.class);
        mongoTemplate = Mockito.mock(MongoTemplate.class);
        auditService = new AuditServiceImpl(repository, mongoTemplate);
        objectMapper = JsonMapper.builder().build();
    }

    @Test
    void recordEventPersistsNewEventAndSkipsDuplicatesIdempotently() {
        AuditEvent event = AuditEvent.of(
                "notif-1", "req-1", UUID.randomUUID(), "u-1",
                NotificationType.EMAIL, AuditStage.SENT, "Channel-Worker", "Sent via Mailpit"
        );

        when(repository.existsById(event.eventId())).thenReturn(false).thenReturn(true);

        auditService.recordEvent(event);
        auditService.recordEvent(event); // Redelivery

        verify(repository, Mockito.times(1)).save(any(NotificationAudit.class));
    }

    @Test
    void kafkaListenerBindsAndClearsMdc() {
        AuditEvent event = AuditEvent.of(
                "notif-2", "req-kafka-audit-1", UUID.randomUUID(), "u-2",
                NotificationType.SMS, AuditStage.ROUTED, "Notification-Processor", "Routed"
        );
        when(repository.existsById(event.eventId())).thenReturn(false);

        AuditKafkaListener listener = new AuditKafkaListener(auditService, objectMapper);
        listener.onAuditMessage(objectMapper.writeValueAsString(event));

        verify(repository).save(any(NotificationAudit.class));
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }

    @Test
    void searchAuditsReturnsPagedResponse() {
        UUID tenantId = UUID.randomUUID();
        NotificationAudit doc = NotificationAudit.fromEvent(AuditEvent.of(
                "notif-3", "req-3", tenantId, "u-3",
                NotificationType.PUSH, AuditStage.DELIVERED, "Channel-Worker", "Delivered"
        ));

        when(mongoTemplate.count(any(Query.class), eq(NotificationAudit.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(NotificationAudit.class))).thenReturn(List.of(doc));

        PagedAuditResponse page = auditService.searchAudits(
                tenantId, "u-3", AuditStage.DELIVERED, NotificationType.PUSH, null, 0, 10
        );

        assertThat(page.items()).hasSize(1);
        assertThat(page.totalElements()).isEqualTo(1L);
        assertThat(page.totalPages()).isEqualTo(1);
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    void auditControllerReturnsTimelineAndSearchWrappedInApiResponse() throws Exception {
        UUID tenantId = UUID.randomUUID();
        AuditEvent event = new AuditEvent(
                "evt-1", "notif-42", "req-42", tenantId, "u-42",
                NotificationType.EMAIL, AuditStage.SENT, "Channel-Worker", "Sent", null, Instant.now()
        );
        NotificationAudit doc = NotificationAudit.fromEvent(event);
        when(repository.findByNotificationIdOrderByOccurredAtAsc("notif-42")).thenReturn(List.of(doc));
        when(mongoTemplate.count(any(Query.class), eq(NotificationAudit.class))).thenReturn(1L);
        when(mongoTemplate.find(any(Query.class), eq(NotificationAudit.class))).thenReturn(List.of(doc));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new AuditController(auditService, new ResponseHandler()))
                .addFilters(new CorrelationIdFilter())
                .build();

        mockMvc.perform(get("/api/v1/audits/notif-42").header(X_CORRELATION_ID, "corr-audit-1"))
                .andExpect(status().isOk())
                .andExpect(header().string(X_CORRELATION_ID, "corr-audit-1"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.requestId").value("corr-audit-1"))
                .andExpect(jsonPath("$.data[0].stage").value("SENT"));

        mockMvc.perform(get("/api/v1/audits").param("stage", "SENT").param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].notificationId").value("notif-42"));

        verify(repository, never()).save(any());
        assertThat(MDC.get(X_REQUEST_ID)).isNull();
    }
}
