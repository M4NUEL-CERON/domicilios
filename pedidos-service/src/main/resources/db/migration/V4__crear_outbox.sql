-- events written in the same transaction as the order change; a relay sends them to the broker afterwards
CREATE TABLE outbox_eventos (
    id           UUID PRIMARY KEY,   -- the event id consumers deduplicate on
    agregado_id  UUID        NOT NULL, -- the order: becomes the message key
    tipo         VARCHAR(50) NOT NULL,
    payload      JSONB       NOT NULL,
    creado_en    TIMESTAMPTZ NOT NULL,
    publicado_en TIMESTAMPTZ
);

-- the relay only asks for pending rows; a partial index stays small because published rows leave it
CREATE INDEX idx_outbox_pendientes ON outbox_eventos (creado_en) WHERE publicado_en IS NULL;
