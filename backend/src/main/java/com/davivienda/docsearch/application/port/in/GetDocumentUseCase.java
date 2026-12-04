package com.davivienda.docsearch.application.port.in;

import com.davivienda.docsearch.domain.Document;

import java.util.UUID;

public interface GetDocumentUseCase {
    Document getById(UUID id);
}
