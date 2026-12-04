package com.davivienda.docsearch.adapter.out.messaging;

import com.davivienda.docsearch.application.port.out.JobPublisherPort;
import com.davivienda.docsearch.shared.config.RabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class RabbitJobPublisherAdapter implements JobPublisherPort {

    private final RabbitTemplate rabbitTemplate;

    public RabbitJobPublisherAdapter(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publishIndexJob(UUID documentId) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.INDEX_EXCHANGE,
                RabbitConfig.INDEX_ROUTING_KEY,
                new IndexDocumentMessage(documentId)
        );
    }
}
