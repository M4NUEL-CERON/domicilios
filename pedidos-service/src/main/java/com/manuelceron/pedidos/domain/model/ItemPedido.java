package com.manuelceron.pedidos.domain.model;

import java.math.BigDecimal;
import java.util.Objects;

/** A line of an order. Immutable value object: it has no id of its own. */
public record ItemPedido(String plato, int cantidad, BigDecimal precioUnitario) {

    public ItemPedido {
        if (plato == null || plato.isBlank()) throw new IllegalArgumentException("El plato es obligatorio");
        if (cantidad < 1) throw new IllegalArgumentException("La cantidad debe ser al menos 1");
        Objects.requireNonNull(precioUnitario, "El precio unitario es obligatorio");
        if (precioUnitario.signum() < 0) throw new IllegalArgumentException("El precio unitario no puede ser negativo");
    }

    public BigDecimal subtotal() {
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }
}
