package com.davivienda.docsearch.application.port.in;

import java.util.UUID;

public interface ProcessDocumentUseCase {
    void process(UUID documentId);
}
