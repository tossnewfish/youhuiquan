package com.youhuiquan.message.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.youhuiquan.message.config.RabbitConfig;
import com.youhuiquan.message.dto.OrderCreateEvent;
import com.youhuiquan.message.dto.OrderTimeoutEvent;
import com.youhuiquan.order.service.OrderService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventConsumer {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public OrderEventConsumer(OrderService orderService, ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.ORDER_CREATE_QUEUE)
    public void onOrderCreate(String payload) throws Exception {
        OrderCreateEvent event = objectMapper.readValue(payload, OrderCreateEvent.class);
        orderService.handleOrderCreate(event);
    }

    @RabbitListener(queues = RabbitConfig.ORDER_TIMEOUT_QUEUE)
    public void onOrderTimeout(String payload) throws Exception {
        OrderTimeoutEvent event = objectMapper.readValue(payload, OrderTimeoutEvent.class);
        orderService.handleOrderTimeout(event);
    }
}
