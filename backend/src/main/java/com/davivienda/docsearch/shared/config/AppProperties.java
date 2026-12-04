package com.davivienda.docsearch.shared.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Storage storage,
        Search search,
        Cors cors
) {
    public record Storage(String path) {
    }

    public record Search(String language) {
    }

    public record Cors(List<String> allowedOrigins) {
    }
}
