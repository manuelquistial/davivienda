package com.davivienda.docsearch.domain;

import java.time.Instant;
import java.util.UUID;

public record DocumentStatusEvent(
        UUID documentId,
        DocumentStatus status,
        String title,
        String errorMessage,
        Instant occurredAt
) {
    public static DocumentStatusEvent from(Document document) {
        return new DocumentStatusEvent(
                document.getId(),
                document.getStatus(),
                document.getTitle(),
                document.getErrorMessage(),
                Instant.now()
        );
    }
}
