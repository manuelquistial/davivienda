package com.davivienda.docsearch.adapter.out.persistence;

import com.davivienda.docsearch.domain.Document;

final class DocumentMapper {

    private DocumentMapper() {
    }

    static DocumentJpaEntity toEntity(Document document) {
        DocumentJpaEntity entity = new DocumentJpaEntity();
        entity.setId(document.getId());
        entity.setTitle(document.getTitle());
        entity.setAuthor(document.getAuthor());
        entity.setCategory(document.getCategory());
        entity.setTags(document.getTags());
        entity.setVersionLabel(document.getVersionLabel());
        entity.setOriginalFilename(document.getOriginalFilename());
        entity.setContentType(document.getContentType());
        entity.setStoragePath(document.getStoragePath());
        entity.setContentText(document.getContentText());
        entity.setStatus(document.getStatus());
        entity.setErrorMessage(document.getErrorMessage());
        entity.setCreatedAt(document.getCreatedAt());
        entity.setUpdatedAt(document.getUpdatedAt());
        return entity;
    }

    static Document toDomain(DocumentJpaEntity entity) {
        return new Document(
                entity.getId(),
                entity.getTitle(),
                entity.getAuthor(),
                entity.getCategory(),
                entity.getTags(),
                entity.getVersionLabel(),
                entity.getOriginalFilename(),
                entity.getContentType(),
                entity.getStoragePath(),
                entity.getContentText(),
                entity.getStatus(),
                entity.getErrorMessage(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
