CREATE TABLE pings (
    id         VARCHAR(26) PRIMARY KEY,
    label      TEXT        NOT NULL,
    done       BOOLEAN     NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
