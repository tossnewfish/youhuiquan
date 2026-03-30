package com.youhuiquan.message.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.youhuiquan.message.config.RabbitConfig;
import com.youhuiquan.message.dto.OrderCreateEvent;
import com.youhuiquan.message.entity.MessageOutbox;
import com.youhuiquan.message.entity.OutboxStatus;
import com.youhuiquan.message.repository.MessageOutboxRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxMessageServiceTest {

    @Mock
    private MessageOutboxRepository outboxRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private OutboxMessageService outboxMessageService;

    @BeforeEach
    void setUp() {
        outboxMessageService = new OutboxMessageService(outboxRepository, rabbitTemplate, new ObjectMapper());
        when(outboxRepository.save(any(MessageOutbox.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void should_mark_sent_when_save_and_send_success() {
        outboxMessageService.saveAndTrySend(
                EventType.ORDER_CREATE,
                new OrderCreateEvent("OD1", 1L, 2L)
        );

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfig.EXCHANGE),
                eq(RabbitConfig.ORDER_CREATE_ROUTING_KEY),
                anyString()
        );

        ArgumentCaptor<MessageOutbox> captor = ArgumentCaptor.forClass(MessageOutbox.class);
        verify(outboxRepository, org.mockito.Mockito.atLeast(2)).save(captor.capture());
        MessageOutbox last = captor.getValue();
        assertEquals(OutboxStatus.SENT, last.getStatus());
    }

    @Test
    void should_increment_retry_count_when_retry_send_fails() {
        MessageOutbox pending = new MessageOutbox();
        pending.setEventType(EventType.ORDER_CREATE);
        pending.setPayload("{\"orderNo\":\"OD2\"}");
        pending.setStatus(OutboxStatus.PENDING);
        pending.setRetryCount(0);
        pending.setNextRetryAt(LocalDateTime.now().minusSeconds(5));

        when(outboxRepository.findTop100ByStatusInAndNextRetryAtBeforeOrderByIdAsc(anyList(), any(LocalDateTime.class)))
                .thenReturn(List.of(pending));

        doThrow(new RuntimeException("boom")).when(rabbitTemplate)
                .convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ORDER_CREATE_ROUTING_KEY, pending.getPayload());

        outboxMessageService.retryPending();

        assertEquals(OutboxStatus.PENDING, pending.getStatus());
        assertEquals(1, pending.getRetryCount());
        assertTrue(pending.getLastError().contains("boom"));
    }

    @Test
    void should_mark_failed_when_retry_count_reaches_limit() {
        MessageOutbox pending = new MessageOutbox();
        pending.setEventType(EventType.ORDER_CREATE);
        pending.setPayload("{\"orderNo\":\"OD3\"}");
        pending.setStatus(OutboxStatus.PENDING);
        pending.setRetryCount(9);
        pending.setNextRetryAt(LocalDateTime.now().minusSeconds(5));

        when(outboxRepository.findTop100ByStatusInAndNextRetryAtBeforeOrderByIdAsc(anyList(), any(LocalDateTime.class)))
                .thenReturn(List.of(pending));

        doThrow(new RuntimeException("final-fail")).when(rabbitTemplate)
                .convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ORDER_CREATE_ROUTING_KEY, pending.getPayload());

        outboxMessageService.retryPending();

        assertEquals(OutboxStatus.FAILED, pending.getStatus());
        assertEquals(10, pending.getRetryCount());
        assertTrue(pending.getLastError().contains("final-fail"));
    }
}
