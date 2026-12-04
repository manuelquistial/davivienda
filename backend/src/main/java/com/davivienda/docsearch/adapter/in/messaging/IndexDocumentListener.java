package com.davivienda.docsearch.adapter.in.messaging;

import com.davivienda.docsearch.adapter.out.messaging.IndexDocumentMessage;
import com.davivienda.docsearch.application.port.in.ProcessDocumentUseCase;
import com.davivienda.docsearch.shared.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class IndexDocumentListener {

    private static final Logger log = LoggerFactory.getLogger(IndexDocumentListener.class);

    private final ProcessDocumentUseCase processDocumentUseCase;

    public IndexDocumentListener(ProcessDocumentUseCase processDocumentUseCase) {
        this.processDocumentUseCase = processDocumentUseCase;
    }

    @RabbitListener(queues = RabbitConfig.INDEX_QUEUE)
    public void onMessage(IndexDocumentMessage message) {
        log.info("Received index job for document {}", message.documentId());
        processDocumentUseCase.process(message.documentId());
    }
}
