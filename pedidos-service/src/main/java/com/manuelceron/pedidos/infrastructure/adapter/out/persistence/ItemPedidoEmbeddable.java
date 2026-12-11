package com.manuelceron.pedidos.infrastructure.adapter.out.persistence;

import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
record ItemPedidoEmbeddable(String plato, int cantidad, BigDecimal precioUnitario) {
}
