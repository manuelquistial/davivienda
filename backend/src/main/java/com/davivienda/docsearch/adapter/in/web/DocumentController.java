package com.davivienda.docsearch.adapter.in.web;

import com.davivienda.docsearch.adapter.out.realtime.SseEmitterHub;
import com.davivienda.docsearch.application.port.in.GetDocumentUseCase;
import com.davivienda.docsearch.application.port.in.SearchDocumentsUseCase;
import com.davivienda.docsearch.application.port.in.UploadDocumentUseCase;
import com.davivienda.docsearch.application.port.out.FileStoragePort;
import com.davivienda.docsearch.domain.Document;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/documents")
@Tag(name = "Documents")
public class DocumentController {

    private final UploadDocumentUseCase uploadDocumentUseCase;
    private final SearchDocumentsUseCase searchDocumentsUseCase;
    private final GetDocumentUseCase getDocumentUseCase;
    private final FileStoragePort fileStoragePort;
    private final SseEmitterHub sseEmitterHub;

    public DocumentController(
            UploadDocumentUseCase uploadDocumentUseCase,
            SearchDocumentsUseCase searchDocumentsUseCase,
            GetDocumentUseCase getDocumentUseCase,
            FileStoragePort fileStoragePort,
            SseEmitterHub sseEmitterHub
    ) {
        this.uploadDocumentUseCase = uploadDocumentUseCase;
        this.searchDocumentsUseCase = searchDocumentsUseCase;
        this.getDocumentUseCase = getDocumentUseCase;
        this.fileStoragePort = fileStoragePort;
        this.sseEmitterHub = sseEmitterHub;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Sube un documento y lo encola para indexación asíncrona")
    public ResponseEntity<DocumentDtos.UploadResponse> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam("title") String title,
            @RequestParam("author") String author,
            @RequestParam("category") String category,
            @RequestParam(value = "tags", required = false) String tags,
            @RequestParam(value = "version", required = false) String version
    ) throws IOException {
        Document document = uploadDocumentUseCase.upload(new UploadDocumentUseCase.UploadDocumentCommand(
                title,
                author,
                category,
                tags,
                version,
                file.getOriginalFilename(),
                file.getContentType(),
                file.getBytes()
        ));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(DocumentDtos.UploadResponse.from(document));
    }

    @GetMapping("/search")
    @Operation(summary = "Búsqueda full-text (PostgreSQL tsvector/GIN, sin LIKE)")
    public DocumentDtos.SearchResponse search(
            @RequestParam("q") String q,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "pageSize", defaultValue = "10") int pageSize
    ) {
        return DocumentDtos.SearchResponse.from(searchDocumentsUseCase.search(q, page, pageSize));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalle de documento para el visor")
    public DocumentDtos.DocumentResponse get(@PathVariable UUID id) {
        return DocumentDtos.DocumentResponse.from(getDocumentUseCase.getById(id));
    }

    @GetMapping("/{id}/file")
    @Operation(summary = "Descarga del archivo original")
    public ResponseEntity<InputStreamResource> download(@PathVariable UUID id) {
        Document document = getDocumentUseCase.getById(id);
        InputStreamResource resource = new InputStreamResource(fileStoragePort.open(document.getStoragePath()));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + document.getOriginalFilename() + "\"")
                .contentType(MediaType.parseMediaType(document.getContentType()))
                .body(resource);
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "SSE: notificaciones de estado INDEXADO/ERROR")
    public SseEmitter events() {
        return sseEmitterHub.subscribe();
    }
}
