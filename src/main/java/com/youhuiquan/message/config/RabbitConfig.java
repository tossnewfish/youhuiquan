package com.youhuiquan.message.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "seckill.event.exchange";
    public static final String ORDER_CREATE_QUEUE = "order.create.q";
    public static final String ORDER_TIMEOUT_DELAY_QUEUE = "order.timeout.delay.q";
    public static final String ORDER_TIMEOUT_QUEUE = "order.timeout.q";

    public static final String ORDER_CREATE_ROUTING_KEY = "order.create";
    public static final String ORDER_TIMEOUT_DELAY_ROUTING_KEY = "order.timeout.delay";
    public static final String ORDER_TIMEOUT_ROUTING_KEY = "order.timeout.check";

    @Bean
    public DirectExchange eventExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue orderCreateQueue() {
        return QueueBuilder.durable(ORDER_CREATE_QUEUE).build();
    }

    @Bean
    public Queue orderTimeoutDelayQueue() {
        return QueueBuilder.durable(ORDER_TIMEOUT_DELAY_QUEUE)
                .withArgument("x-message-ttl", 300000)
                .withArgument("x-dead-letter-exchange", EXCHANGE)
                .withArgument("x-dead-letter-routing-key", ORDER_TIMEOUT_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue orderTimeoutQueue() {
        return QueueBuilder.durable(ORDER_TIMEOUT_QUEUE).build();
    }

    @Bean
    public Binding orderCreateBinding(Queue orderCreateQueue, DirectExchange eventExchange) {
        return BindingBuilder.bind(orderCreateQueue).to(eventExchange).with(ORDER_CREATE_ROUTING_KEY);
    }

    @Bean
    public Binding orderTimeoutDelayBinding(Queue orderTimeoutDelayQueue, DirectExchange eventExchange) {
        return BindingBuilder.bind(orderTimeoutDelayQueue).to(eventExchange).with(ORDER_TIMEOUT_DELAY_ROUTING_KEY);
    }

    @Bean
    public Binding orderTimeoutBinding(Queue orderTimeoutQueue, DirectExchange eventExchange) {
        return BindingBuilder.bind(orderTimeoutQueue).to(eventExchange).with(ORDER_TIMEOUT_ROUTING_KEY);
    }
}
