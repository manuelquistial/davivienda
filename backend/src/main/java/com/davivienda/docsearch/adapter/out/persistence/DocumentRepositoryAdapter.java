package com.davivienda.docsearch.adapter.out.persistence;

import com.davivienda.docsearch.application.port.out.DocumentRepositoryPort;
import com.davivienda.docsearch.domain.Document;
import com.davivienda.docsearch.shared.config.AppProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Component
public class DocumentRepositoryAdapter implements DocumentRepositoryPort {

    private final SpringDataDocumentRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final AppProperties appProperties;

    public DocumentRepositoryAdapter(
            SpringDataDocumentRepository repository,
            JdbcTemplate jdbcTemplate,
            AppProperties appProperties
    ) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
        this.appProperties = appProperties;
    }

    @Override
    public Document save(Document document) {
        DocumentJpaEntity saved = repository.save(DocumentMapper.toEntity(document));
        return DocumentMapper.toDomain(saved);
    }

    @Override
    public Optional<Document> findById(UUID id) {
        return repository.findById(id).map(DocumentMapper::toDomain);
    }

    @Override
    @Transactional
    public Document updateIndexed(Document document) {
        String language = appProperties.search().language();
        jdbcTemplate.update("""
                        UPDATE documents
                        SET content_text = ?,
                            status = ?,
                            error_message = NULL,
                            updated_at = ?,
                            search_vector = to_tsvector(?::regconfig,
                                coalesce(title, '') || ' ' ||
                                coalesce(author, '') || ' ' ||
                                coalesce(category, '') || ' ' ||
                                coalesce(tags, '') || ' ' ||
                                coalesce(version_label, '') || ' ' ||
                                coalesce(?, '')
                            )
                        WHERE id = ?
                        """,
                document.getContentText(),
                document.getStatus().name(),
                java.sql.Timestamp.from(document.getUpdatedAt()),
                language,
                document.getContentText(),
                document.getId()
        );
        return document;
    }

    @Override
    @Transactional
    public Document updateError(Document document) {
        jdbcTemplate.update("""
                        UPDATE documents
                        SET status = ?,
                            error_message = ?,
                            updated_at = ?
                        WHERE id = ?
                        """,
                document.getStatus().name(),
                document.getErrorMessage(),
                java.sql.Timestamp.from(document.getUpdatedAt()),
                document.getId()
        );
        return document;
    }
}
