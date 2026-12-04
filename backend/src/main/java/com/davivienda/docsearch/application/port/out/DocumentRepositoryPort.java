package com.davivienda.docsearch.application.port.out;

import com.davivienda.docsearch.domain.Document;

import java.util.Optional;
import java.util.UUID;

public interface DocumentRepositoryPort {
    Document save(Document document);

    Optional<Document> findById(UUID id);

    Document updateIndexed(Document document);

    Document updateError(Document document);
}
