CREATE TABLE incidents (
    id UUID PRIMARY KEY,
    service VARCHAR(120) NOT NULL CHECK (service ~ '[^[:space:]]'),
    description TEXT NOT NULL CHECK (description ~ '[^[:space:]]'),
    status VARCHAR(16) NOT NULL CHECK (status IN ('PENDING', 'ANALYZING', 'COMPLETED', 'FAILED')),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    CHECK (updated_at >= created_at)
);

CREATE INDEX incidents_created_id_idx ON incidents (created_at DESC, id DESC);
CREATE INDEX incidents_status_created_id_idx ON incidents (status, created_at DESC, id DESC);
