package com.davivienda.docsearch.adapter.out.persistence;

import com.davivienda.docsearch.application.port.out.SearchPort;
import com.davivienda.docsearch.domain.SearchHit;
import com.davivienda.docsearch.shared.config.AppProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class PostgresSearchAdapter implements SearchPort {

    private final JdbcTemplate jdbcTemplate;
    private final AppProperties appProperties;

    public PostgresSearchAdapter(JdbcTemplate jdbcTemplate, AppProperties appProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.appProperties = appProperties;
    }

    @Override
    public Page search(String query, int page, int pageSize) {
        String language = appProperties.search().language();
        int offset = page * pageSize;

        Long total = jdbcTemplate.queryForObject("""
                        SELECT COUNT(*)
                        FROM documents d,
                             websearch_to_tsquery(?::regconfig, ?) q
                        WHERE d.status = 'INDEXADO'
                          AND d.search_vector @@ q
                        """,
                Long.class,
                language,
                query
        );

        List<SearchHit> items = jdbcTemplate.query("""
                        SELECT d.id,
                               d.title,
                               d.author,
                               d.category,
                               d.tags,
                               d.version_label,
                               ts_rank(d.search_vector, q) AS rank,
                               ts_headline(
                                   ?::regconfig,
                                   coalesce(d.content_text, ''),
                                   q,
                                   'StartSel=<mark>, StopSel=</mark>, MaxWords=40, MinWords=15, MaxFragments=2'
                               ) AS highlight
                        FROM documents d,
                             websearch_to_tsquery(?::regconfig, ?) q
                        WHERE d.status = 'INDEXADO'
                          AND d.search_vector @@ q
                        ORDER BY rank DESC, d.updated_at DESC
                        LIMIT ? OFFSET ?
                        """,
                (rs, rowNum) -> new SearchHit(
                        UUID.fromString(rs.getString("id")),
                        rs.getString("title"),
                        rs.getString("author"),
                        rs.getString("category"),
                        rs.getString("tags"),
                        rs.getString("version_label"),
                        rs.getString("highlight"),
                        rs.getDouble("rank")
                ),
                language,
                language,
                query,
                pageSize,
                offset
        );

        return new Page(items, total == null ? 0 : total);
    }
}
