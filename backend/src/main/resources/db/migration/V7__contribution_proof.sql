CREATE TABLE contribution_proof (
    id                BIGSERIAL    PRIMARY KEY,
    contribution_id   BIGINT       NOT NULL UNIQUE REFERENCES contribution (id) ON DELETE CASCADE,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename   VARCHAR(120) NOT NULL UNIQUE,
    content_type      VARCHAR(100) NOT NULL,
    size_bytes        BIGINT       NOT NULL CHECK (size_bytes > 0),
    uploaded_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
