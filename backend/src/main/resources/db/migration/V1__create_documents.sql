CREATE EXTENSION IF NOT EXISTS "pgcrypto";

CREATE TABLE documents (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title           VARCHAR(255) NOT NULL,
    author          VARCHAR(255) NOT NULL,
    category        VARCHAR(120) NOT NULL,
    tags            TEXT,
    version_label   VARCHAR(64) NOT NULL,
    original_filename VARCHAR(512) NOT NULL,
    content_type    VARCHAR(120) NOT NULL,
    storage_path    VARCHAR(1024) NOT NULL,
    content_text    TEXT,
    status          VARCHAR(32) NOT NULL,
    error_message   TEXT,
    search_vector   TSVECTOR,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_documents_status ON documents (status);
CREATE INDEX idx_documents_search_vector ON documents USING GIN (search_vector);
