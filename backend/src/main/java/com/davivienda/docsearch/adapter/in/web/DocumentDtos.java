package com.davivienda.docsearch.adapter.in.web;

import com.davivienda.docsearch.application.port.in.SearchDocumentsUseCase;
import com.davivienda.docsearch.domain.Document;
import com.davivienda.docsearch.domain.DocumentStatus;
import com.davivienda.docsearch.domain.SearchHit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DocumentDtos {

    private DocumentDtos() {
    }

    public record UploadResponse(
            UUID id,
            DocumentStatus status,
            String title,
            Instant createdAt
    ) {
        public static UploadResponse from(Document document) {
            return new UploadResponse(
                    document.getId(),
                    document.getStatus(),
                    document.getTitle(),
                    document.getCreatedAt()
            );
        }
    }

    public record DocumentResponse(
            UUID id,
            String title,
            String author,
            String category,
            String tags,
            String version,
            String originalFilename,
            String contentType,
            DocumentStatus status,
            String errorMessage,
            String contentText,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static DocumentResponse from(Document document) {
            return new DocumentResponse(
                    document.getId(),
                    document.getTitle(),
                    document.getAuthor(),
                    document.getCategory(),
                    document.getTags(),
                    document.getVersionLabel(),
                    document.getOriginalFilename(),
                    document.getContentType(),
                    document.getStatus(),
                    document.getErrorMessage(),
                    document.getContentText(),
                    document.getCreatedAt(),
                    document.getUpdatedAt()
            );
        }
    }

    public record SearchHitResponse(
            UUID id,
            String title,
            String author,
            String category,
            String tags,
            String version,
            String highlight,
            double rank
    ) {
        public static SearchHitResponse from(SearchHit hit) {
            return new SearchHitResponse(
                    hit.id(),
                    hit.title(),
                    hit.author(),
                    hit.category(),
                    hit.tags(),
                    hit.versionLabel(),
                    hit.highlight(),
                    hit.rank()
            );
        }
    }

    public record SearchResponse(
            List<SearchHitResponse> items,
            long total,
            int page,
            int pageSize,
            long tookMs
    ) {
        public static SearchResponse from(SearchDocumentsUseCase.SearchResult result) {
            return new SearchResponse(
                    result.items().stream().map(SearchHitResponse::from).toList(),
                    result.total(),
                    result.page(),
                    result.pageSize(),
                    result.tookMs()
            );
        }
    }
}
