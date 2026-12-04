package com.davivienda.docsearch.application.service;

import com.davivienda.docsearch.application.port.in.GetDocumentUseCase;
import com.davivienda.docsearch.application.port.in.ProcessDocumentUseCase;
import com.davivienda.docsearch.application.port.in.SearchDocumentsUseCase;
import com.davivienda.docsearch.application.port.in.UploadDocumentUseCase;
import com.davivienda.docsearch.application.port.out.DocumentEventsPort;
import com.davivienda.docsearch.application.port.out.DocumentRepositoryPort;
import com.davivienda.docsearch.application.port.out.FileStoragePort;
import com.davivienda.docsearch.application.port.out.JobPublisherPort;
import com.davivienda.docsearch.application.port.out.SearchPort;
import com.davivienda.docsearch.application.port.out.TextExtractorPort;
import com.davivienda.docsearch.domain.Document;
import com.davivienda.docsearch.domain.DocumentStatusEvent;
import com.davivienda.docsearch.shared.error.NotFoundException;
import com.davivienda.docsearch.shared.error.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class DocumentApplicationService implements
        UploadDocumentUseCase,
        SearchDocumentsUseCase,
        GetDocumentUseCase,
        ProcessDocumentUseCase {

    private static final Logger log = LoggerFactory.getLogger(DocumentApplicationService.class);

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("txt", "pdf", "md", "markdown");
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "text/plain",
            "text/markdown",
            "application/pdf",
            "application/octet-stream"
    );

    private final DocumentRepositoryPort documentRepository;
    private final FileStoragePort fileStorage;
    private final JobPublisherPort jobPublisher;
    private final TextExtractorPort textExtractor;
    private final DocumentEventsPort documentEvents;
    private final SearchPort searchPort;

    public DocumentApplicationService(
            DocumentRepositoryPort documentRepository,
            FileStoragePort fileStorage,
            JobPublisherPort jobPublisher,
            TextExtractorPort textExtractor,
            DocumentEventsPort documentEvents,
            SearchPort searchPort
    ) {
        this.documentRepository = documentRepository;
        this.fileStorage = fileStorage;
        this.jobPublisher = jobPublisher;
        this.textExtractor = textExtractor;
        this.documentEvents = documentEvents;
        this.searchPort = searchPort;
    }

    @Override
    @Transactional
    public Document upload(UploadDocumentCommand command) {
        validateUpload(command);

        UUID provisionalId = UUID.randomUUID();
        String storagePath = fileStorage.store(
                provisionalId.toString(),
                command.originalFilename(),
                command.content()
        );

        Document document = new Document(
                provisionalId,
                command.title().trim(),
                command.author().trim(),
                command.category().trim(),
                normalizeTags(command.tags()),
                resolveVersion(command.versionLabel(), command.originalFilename()),
                command.originalFilename(),
                command.contentType(),
                storagePath,
                null,
                com.davivienda.docsearch.domain.DocumentStatus.PROCESANDO,
                null,
                java.time.Instant.now(),
                java.time.Instant.now()
        );

        Document saved = documentRepository.save(document);
        publishIndexJobAfterCommit(saved.getId());
        log.info("Document {} accepted for processing", saved.getId());
        return saved;
    }

    private void publishIndexJobAfterCommit(UUID documentId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    jobPublisher.publishIndexJob(documentId);
                }
            });
            return;
        }
        jobPublisher.publishIndexJob(documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchResult search(String query, int page, int pageSize) {
        if (query == null || query.isBlank()) {
            throw new ValidationException("El parámetro q es obligatorio");
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(pageSize, 1), 50);

        long started = System.currentTimeMillis();
        SearchPort.Page result = searchPort.search(query.trim(), safePage, safeSize);
        long tookMs = System.currentTimeMillis() - started;
        return new SearchResult(result.items(), result.total(), safePage, safeSize, tookMs);
    }

    @Override
    @Transactional(readOnly = true)
    public Document getById(UUID id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Documento no encontrado: " + id));
    }

    @Override
    @Transactional
    public void process(UUID documentId) {
        Document document = documentRepository.findById(documentId)
                .orElseThrow(() -> new NotFoundException("Documento no encontrado: " + documentId));

        try {
            byte[] bytes = fileStorage.readAll(document.getStoragePath());
            String text = textExtractor.extract(
                    document.getOriginalFilename(),
                    document.getContentType(),
                    bytes
            );
            if (text == null || text.isBlank()) {
                throw new ValidationException("No se pudo extraer texto del documento");
            }
            document.markIndexed(text);
            Document updated = documentRepository.updateIndexed(document);
            documentEvents.publish(DocumentStatusEvent.from(updated));
            log.info("Document {} indexed successfully", documentId);
        } catch (Exception ex) {
            log.error("Failed to index document {}", documentId, ex);
            document.markError(ex.getMessage() == null ? "Error de indexación" : ex.getMessage());
            Document updated = documentRepository.updateError(document);
            documentEvents.publish(DocumentStatusEvent.from(updated));
        }
    }

    private void validateUpload(UploadDocumentCommand command) {
        if (command.content() == null || command.content().length == 0) {
            throw new ValidationException("El archivo es obligatorio");
        }
        if (isBlank(command.title()) || isBlank(command.author()) || isBlank(command.category())) {
            throw new ValidationException("title, author y category son obligatorios");
        }
        String filename = command.originalFilename() == null ? "" : command.originalFilename();
        String extension = extensionOf(filename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ValidationException("Formato no permitido. Use TXT, PDF o Markdown");
        }
        String contentType = command.contentType() == null ? "" : command.contentType().toLowerCase(Locale.ROOT);
        if (!contentType.isBlank() && !ALLOWED_CONTENT_TYPES.contains(contentType)
                && !contentType.startsWith("text/")) {
            throw new ValidationException("Content-Type no permitido: " + contentType);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String extensionOf(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0) {
            return "";
        }
        return filename.substring(idx + 1).toLowerCase(Locale.ROOT);
    }

    private static String normalizeTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return "";
        }
        return tags.trim();
    }

    /**
     * La versión es metadato del documento, no algo que el usuario deba inventar en el formulario.
     * Prioridad: valor explícito → patrón en el nombre del archivo (v1.2 / _1.0) → default 1.0.
     */
    static String resolveVersion(String explicitVersion, String originalFilename) {
        if (explicitVersion != null && !explicitVersion.isBlank()) {
            return explicitVersion.trim();
        }
        if (originalFilename != null) {
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("(?:^|[ _.-])v?(\\d+(?:\\.\\d+){0,2})(?=[ _.-]|\\.|$)", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(originalFilename);
            if (matcher.find()) {
                return matcher.group(1);
            }
        }
        return "1.0";
    }
}
