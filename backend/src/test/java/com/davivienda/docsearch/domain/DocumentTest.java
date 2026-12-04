package com.davivienda.docsearch.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DocumentTest {

    @Test
    void createNewStartsAsProcesando() {
        Document document = Document.createNew(
                "Arquitectura",
                "Ana",
                "Backend",
                "spring,fts",
                "1.0",
                "guia.md",
                "text/markdown",
                "id/guia.md"
        );

        assertEquals(DocumentStatus.PROCESANDO, document.getStatus());
        assertNull(document.getContentText());
    }

    @Test
    void markIndexedTransitionsToIndexado() {
        Document document = Document.createNew(
                "Arquitectura", "Ana", "Backend", "spring", "1.0",
                "guia.md", "text/markdown", "id/guia.md"
        );

        document.markIndexed("contenido indexable");

        assertEquals(DocumentStatus.INDEXADO, document.getStatus());
        assertEquals("contenido indexable", document.getContentText());
        assertNull(document.getErrorMessage());
    }

    @Test
    void markErrorTransitionsToError() {
        Document document = Document.createNew(
                "Arquitectura", "Ana", "Backend", "spring", "1.0",
                "guia.md", "text/markdown", "id/guia.md"
        );

        document.markError("falló extracción");

        assertEquals(DocumentStatus.ERROR, document.getStatus());
        assertEquals("falló extracción", document.getErrorMessage());
    }
}
