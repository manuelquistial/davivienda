package com.davivienda.docsearch.adapter.in.messaging;

import com.davivienda.docsearch.adapter.out.realtime.SseEmitterHub;
import com.davivienda.docsearch.domain.DocumentStatusEvent;
import com.davivienda.docsearch.shared.config.RabbitConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class DocumentStatusListener {

    private final SseEmitterHub sseEmitterHub;

    public DocumentStatusListener(SseEmitterHub sseEmitterHub) {
        this.sseEmitterHub = sseEmitterHub;
    }

    @RabbitListener(queues = "#{statusQueue.name}")
    public void onStatus(DocumentStatusEvent event) {
        sseEmitterHub.broadcast(event);
    }
}
