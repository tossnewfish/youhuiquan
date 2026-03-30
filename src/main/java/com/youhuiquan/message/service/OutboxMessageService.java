package com.youhuiquan.message.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.youhuiquan.message.config.RabbitConfig;
import com.youhuiquan.message.entity.MessageOutbox;
import com.youhuiquan.message.entity.OutboxStatus;
import com.youhuiquan.message.repository.MessageOutboxRepository;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OutboxMessageService {

    private final MessageOutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public OutboxMessageService(MessageOutboxRepository outboxRepository,
                                RabbitTemplate rabbitTemplate,
                                ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void saveAndTrySend(String eventType, Object payloadObject) {
        MessageOutbox outbox = new MessageOutbox();
        outbox.setEventType(eventType);
        outbox.setPayload(toJson(payloadObject));
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setRetryCount(0);
        outbox.setNextRetryAt(LocalDateTime.now());
        outboxRepository.save(outbox);

        trySend(outbox);
    }

    @Scheduled(fixedDelay = 10000)
    @Transactional
    public void retryPending() {
        List<MessageOutbox> pending = outboxRepository.findTop100ByStatusInAndNextRetryAtBeforeOrderByIdAsc(
                List.of(OutboxStatus.PENDING),
                LocalDateTime.now().plusSeconds(1)
        );

        for (MessageOutbox outbox : pending) {
            trySend(outbox);
        }
    }

    private void trySend(MessageOutbox outbox) {
        try {
            rabbitTemplate.convertAndSend(
                    RabbitConfig.EXCHANGE,
                    routingKey(outbox.getEventType()),
                    outbox.getPayload()
            );
            outbox.setStatus(OutboxStatus.SENT);
            outbox.setLastError(null);
        } catch (Exception e) {
            int retry = outbox.getRetryCount() + 1;
            outbox.setRetryCount(retry);
            outbox.setStatus(retry >= 10 ? OutboxStatus.FAILED : OutboxStatus.PENDING);
            outbox.setNextRetryAt(LocalDateTime.now().plusSeconds(Math.min(300, 1L << Math.min(8, retry))));
            outbox.setLastError(shortMessage(e));
        }
        outboxRepository.save(outbox);
    }

    private String toJson(Object payloadObject) {
        try {
            return objectMapper.writeValueAsString(payloadObject);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Serialize payload failed", e);
        }
    }

    private String routingKey(String eventType) {
        if (EventType.ORDER_CREATE.equals(eventType)) {
            return RabbitConfig.ORDER_CREATE_ROUTING_KEY;
        }
        if (EventType.ORDER_TIMEOUT_DELAY.equals(eventType)) {
            return RabbitConfig.ORDER_TIMEOUT_DELAY_ROUTING_KEY;
        }
        throw new IllegalArgumentException("Unsupported event type: " + eventType);
    }

    private String shortMessage(Exception e) {
        String message = e.getMessage();
        if (message == null) {
            return "send message failed";
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }
}
