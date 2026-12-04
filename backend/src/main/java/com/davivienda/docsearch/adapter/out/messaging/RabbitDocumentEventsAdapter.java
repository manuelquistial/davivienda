package com.davivienda.docsearch.adapter.out.messaging;

import com.davivienda.docsearch.application.port.out.DocumentEventsPort;
import com.davivienda.docsearch.domain.DocumentStatusEvent;
import com.davivienda.docsearch.shared.config.RabbitConfig;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class RabbitDocumentEventsAdapter implements DocumentEventsPort {

    private final RabbitTemplate rabbitTemplate;

    public RabbitDocumentEventsAdapter(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publish(DocumentStatusEvent event) {
        rabbitTemplate.convertAndSend(RabbitConfig.STATUS_EXCHANGE, "", event);
    }
}
