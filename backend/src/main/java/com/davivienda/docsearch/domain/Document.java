package com.davivienda.docsearch.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class Document {

    private final UUID id;
    private String title;
    private String author;
    private String category;
    private String tags;
    private String versionLabel;
    private String originalFilename;
    private String contentType;
    private String storagePath;
    private String contentText;
    private DocumentStatus status;
    private String errorMessage;
    private final Instant createdAt;
    private Instant updatedAt;

    public Document(
            UUID id,
            String title,
            String author,
            String category,
            String tags,
            String versionLabel,
            String originalFilename,
            String contentType,
            String storagePath,
            String contentText,
            DocumentStatus status,
            String errorMessage,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id);
        this.title = title;
        this.author = author;
        this.category = category;
        this.tags = tags;
        this.versionLabel = versionLabel;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.storagePath = storagePath;
        this.contentText = contentText;
        this.status = status;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Document createNew(
            String title,
            String author,
            String category,
            String tags,
            String versionLabel,
            String originalFilename,
            String contentType,
            String storagePath
    ) {
        Instant now = Instant.now();
        return new Document(
                UUID.randomUUID(),
                title,
                author,
                category,
                tags,
                versionLabel,
                originalFilename,
                contentType,
                storagePath,
                null,
                DocumentStatus.PROCESANDO,
                null,
                now,
                now
        );
    }

    public void markIndexed(String extractedText) {
        this.contentText = extractedText;
        this.status = DocumentStatus.INDEXADO;
        this.errorMessage = null;
        this.updatedAt = Instant.now();
    }

    public void markError(String message) {
        this.status = DocumentStatus.ERROR;
        this.errorMessage = message;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public String getCategory() {
        return category;
    }

    public String getTags() {
        return tags;
    }

    public String getVersionLabel() {
        return versionLabel;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public String getContentText() {
        return contentText;
    }

    public DocumentStatus getStatus() {
        return status;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
