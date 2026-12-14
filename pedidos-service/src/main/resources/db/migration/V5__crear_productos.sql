CREATE TABLE productos (
    id             UUID PRIMARY KEY,
    -- restaurants are users: the foreign key rejects a menu for someone who does not exist
    restaurante_id UUID           NOT NULL REFERENCES usuarios (id),
    nombre         VARCHAR(120)   NOT NULL,
    precio         NUMERIC(12, 2) NOT NULL CHECK (precio > 0),
    disponible     BOOLEAN        NOT NULL
);

-- serves "the menu of restaurant X" (on a cache miss) and the foreign key
CREATE INDEX idx_productos_restaurante ON productos (restaurante_id);
