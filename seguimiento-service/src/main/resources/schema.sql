CREATE TABLE IF NOT EXISTS ubicaciones (
    id            BIGSERIAL PRIMARY KEY,
    pedido_id     UUID             NOT NULL,
    latitud       DOUBLE PRECISION NOT NULL CHECK (latitud BETWEEN -90 AND 90),
    longitud      DOUBLE PRECISION NOT NULL CHECK (longitud BETWEEN -180 AND 180),
    registrada_en TIMESTAMP WITH TIME ZONE NOT NULL
);

-- "last location of this order" is the hot query
CREATE INDEX IF NOT EXISTS ix_ubicaciones_pedido_fecha ON ubicaciones (pedido_id, registrada_en DESC);
