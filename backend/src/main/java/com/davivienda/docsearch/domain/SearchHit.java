package com.davivienda.docsearch.domain;

import java.util.UUID;

public record SearchHit(
        UUID id,
        String title,
        String author,
        String category,
        String tags,
        String versionLabel,
        String highlight,
        double rank
) {
}
