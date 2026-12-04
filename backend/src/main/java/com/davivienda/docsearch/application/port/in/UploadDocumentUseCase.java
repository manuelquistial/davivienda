package com.davivienda.docsearch.application.port.in;

import com.davivienda.docsearch.domain.Document;

public interface UploadDocumentUseCase {
    Document upload(UploadDocumentCommand command);

    record UploadDocumentCommand(
            String title,
            String author,
            String category,
            String tags,
            String versionLabel,
            String originalFilename,
            String contentType,
            byte[] content
    ) {
    }
}
