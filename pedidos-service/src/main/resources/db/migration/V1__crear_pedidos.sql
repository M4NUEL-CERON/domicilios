CREATE TABLE pedidos (
    id             UUID PRIMARY KEY,
    cliente_id     UUID        NOT NULL,
    restaurante_id UUID        NOT NULL,
    estado         VARCHAR(20) NOT NULL,
    creado_en      TIMESTAMPTZ NOT NULL,
    version        BIGINT      NOT NULL
);

-- serves GET /pedidos?clienteId=...: filter by client, newest first, without a sort step
CREATE INDEX idx_pedidos_cliente_creado ON pedidos (cliente_id, creado_en DESC);

CREATE TABLE items_pedido (
    pedido_id       UUID          NOT NULL REFERENCES pedidos (id),
    linea           INT           NOT NULL,
    plato           VARCHAR(120)  NOT NULL,
    cantidad        INT           NOT NULL CHECK (cantidad > 0),
    precio_unitario NUMERIC(12, 2) NOT NULL CHECK (precio_unitario >= 0),
    -- pedido_id leads the key, so this index also serves the join from pedidos (no separate FK index)
    PRIMARY KEY (pedido_id, linea)
);
