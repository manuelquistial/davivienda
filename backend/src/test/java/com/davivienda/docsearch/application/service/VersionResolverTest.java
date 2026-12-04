package com.davivienda.docsearch.application.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VersionResolverTest {

    @Test
    void usesExplicitVersionWhenProvided() {
        assertEquals("2.3", DocumentApplicationService.resolveVersion("2.3", "guia.md"));
    }

    @Test
    void extractsVersionFromFilename() {
        assertEquals("1.2", DocumentApplicationService.resolveVersion(null, "manual-v1.2.pdf"));
        assertEquals("3.0", DocumentApplicationService.resolveVersion("  ", "spec_3.0.md"));
    }

    @Test
    void defaultsToOneZero() {
        assertEquals("1.0", DocumentApplicationService.resolveVersion(null, "arquitectura.md"));
    }
}
