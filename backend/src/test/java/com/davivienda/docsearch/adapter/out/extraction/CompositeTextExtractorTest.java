package com.davivienda.docsearch.adapter.out.extraction;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CompositeTextExtractorTest {

    private final CompositeTextExtractor extractor = new CompositeTextExtractor();

    @Test
    void extractsMarkdownAsUtf8Text() {
        String text = extractor.extract(
                "readme.md",
                "text/markdown",
                "# Hola FTS\nContenido técnico".getBytes(StandardCharsets.UTF_8)
        );
        assertTrue(text.contains("Hola FTS"));
        assertTrue(text.contains("Contenido técnico"));
    }

    @Test
    void extractsPlainText() {
        String text = extractor.extract(
                "notes.txt",
                "text/plain",
                "índice invertido y ranking".getBytes(StandardCharsets.UTF_8)
        );
        assertTrue(text.contains("índice invertido"));
    }
}
