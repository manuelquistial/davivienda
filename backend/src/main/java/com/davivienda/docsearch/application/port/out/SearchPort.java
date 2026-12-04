package com.davivienda.docsearch.application.port.out;

import com.davivienda.docsearch.domain.SearchHit;

import java.util.List;

public interface SearchPort {
    record Page(List<SearchHit> items, long total) {
    }

    Page search(String query, int page, int pageSize);
}
