package com.davivienda.docsearch.shared.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String INDEX_EXCHANGE = "documents.index.exchange";
    public static final String INDEX_QUEUE = "documents.index.q";
    public static final String INDEX_ROUTING_KEY = "documents.index";
    public static final String INDEX_DLQ = "documents.index.dlq";

    public static final String STATUS_EXCHANGE = "documents.status.exchange";

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public DirectExchange indexExchange() {
        return new DirectExchange(INDEX_EXCHANGE, true, false);
    }

    @Bean
    public Queue indexQueue() {
        return QueueBuilder.durable(INDEX_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", INDEX_DLQ)
                .build();
    }

    @Bean
    public Queue indexDlq() {
        return QueueBuilder.durable(INDEX_DLQ).build();
    }

    @Bean
    public Binding indexBinding(Queue indexQueue, DirectExchange indexExchange) {
        return BindingBuilder.bind(indexQueue).to(indexExchange).with(INDEX_ROUTING_KEY);
    }

    @Bean
    public FanoutExchange statusExchange() {
        return new FanoutExchange(STATUS_EXCHANGE, true, false);
    }

    @Bean
    public Queue statusQueue() {
        return QueueBuilder.nonDurable().exclusive().autoDelete().build();
    }

    @Bean
    public Binding statusBinding(Queue statusQueue, FanoutExchange statusExchange) {
        return BindingBuilder.bind(statusQueue).to(statusExchange);
    }
}

