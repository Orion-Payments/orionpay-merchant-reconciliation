package com.orionpay.merchant.reconciliation.infrastructure.messaging.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class RabbitMQConfig {

    public static final String LIQUIDATION_EXCHANGE = "liquidation.exchange";
    public static final String LIQUIDATION_QUEUE = "liquidation.queue";
    public static final String LIQUIDATION_ROUTING_KEY = "liquidation.key";

    public static final String LIQUIDATION_RETRY_EXCHANGE = "liquidation.retry.exchange";
    public static final String LIQUIDATION_RETRY_QUEUE = "liquidation.retry.queue";
    public static final String LIQUIDATION_RETRY_ROUTING_KEY = "liquidation.retry.key";

    public static final String LIQUIDATION_DLX = "liquidation.dlx";
    public static final String LIQUIDATION_DLQ = "liquidation.dlq";
    public static final String LIQUIDATION_DLQ_ROUTING_KEY = "liquidation.dlq.key";

    // 1. Fila Principal com Dead Letter Exchange (DLX)
    @Bean
    public Queue liquidationQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", LIQUIDATION_RETRY_EXCHANGE);
        args.put("x-dead-letter-routing-key", LIQUIDATION_RETRY_ROUTING_KEY);
        return new Queue(LIQUIDATION_QUEUE, true, false, false, args);
    }

    @Bean
    public DirectExchange liquidationExchange() {
        return new DirectExchange(LIQUIDATION_EXCHANGE);
    }

    @Bean
    public Binding liquidationBinding() {
        return BindingBuilder.bind(liquidationQueue()).to(liquidationExchange()).with(LIQUIDATION_ROUTING_KEY);
    }

    // 2. Fila de Retry (Wait Queue) com TTL de 30 segundos
    @Bean
    public Queue liquidationRetryQueue() {
        Map<String, Object> args = new HashMap<>();
        args.put("x-dead-letter-exchange", LIQUIDATION_EXCHANGE);
        args.put("x-dead-letter-routing-key", LIQUIDATION_ROUTING_KEY);
        args.put("x-message-ttl", 30000); // 30 segundos
        return new Queue(LIQUIDATION_RETRY_QUEUE, true, false, false, args);
    }

    @Bean
    public DirectExchange liquidationRetryExchange() {
        return new DirectExchange(LIQUIDATION_RETRY_EXCHANGE);
    }

    @Bean
    public Binding liquidationRetryBinding() {
        return BindingBuilder.bind(liquidationRetryQueue()).to(liquidationRetryExchange()).with(LIQUIDATION_RETRY_ROUTING_KEY);
    }

    // 3. Fila de Dead Letter (DLQ) para falhas definitivas
    @Bean
    public Queue liquidationDlq() {
        return new Queue(LIQUIDATION_DLQ, true);
    }

    @Bean
    public DirectExchange liquidationDlx() {
        return new DirectExchange(LIQUIDATION_DLX);
    }

    @Bean
    public Binding liquidationDlqBinding() {
        return BindingBuilder.bind(liquidationDlq()).to(liquidationDlx()).with(LIQUIDATION_DLQ_ROUTING_KEY);
    }
}
