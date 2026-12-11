-- serves GET /pedidos for a RESTAURANTE: its orders, newest first
CREATE INDEX idx_pedidos_restaurante_creado ON pedidos (restaurante_id, creado_en DESC);
