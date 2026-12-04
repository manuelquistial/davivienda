package com.davivienda.docsearch.application.port.out;

import com.davivienda.docsearch.domain.DocumentStatusEvent;

public interface DocumentEventsPort {
    void publish(DocumentStatusEvent event);
}
