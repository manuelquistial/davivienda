package com.davivienda.docsearch.application.port.in;

import com.davivienda.docsearch.domain.SearchHit;

import java.util.List;

public interface SearchDocumentsUseCase {
    SearchResult search(String query, int page, int pageSize);

    record SearchResult(List<SearchHit> items, long total, int page, int pageSize, long tookMs) {
    }
}
