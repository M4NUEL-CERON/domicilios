package com.manuelceron.pedidos.domain.model;

import com.manuelceron.pedidos.domain.exception.AccionNoPermitidaException;
import com.manuelceron.pedidos.domain.exception.ProductoNoDisponibleException;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** A dish on a restaurant's menu. Immutable: an edit returns a new value. */
public record Producto(UUID id, UUID restauranteId, String nombre, BigDecimal precio, boolean disponible) {

    public Producto {
        Objects.requireNonNull(id);
        Objects.requireNonNull(restauranteId, "El restaurante es obligatorio");
        if (nombre == null || nombre.isBlank()) throw new IllegalArgumentException("El nombre es obligatorio");
        Objects.requireNonNull(precio, "El precio es obligatorio");
        if (precio.signum() <= 0) throw new IllegalArgumentException("El precio debe ser mayor que cero");
    }

    public static Producto nuevo(UUID restauranteId, String nombre, BigDecimal precio) {
        return new Producto(UUID.randomUUID(), restauranteId, nombre, precio, true);
    }

    /** Only the restaurant that owns the dish may change it. */
    public Producto editar(String nombre, BigDecimal precio, boolean disponible, Actor actor) {
        if (actor.rol() != Rol.RESTAURANTE || !actor.id().equals(restauranteId)) {
            throw new AccionNoPermitidaException("Solo el restaurante dueño puede editar este producto");
        }
        return new Producto(id, restauranteId, nombre, precio, disponible);
    }

    /** The order keeps a copy of name and price: a later price change does not rewrite past orders. */
    public ItemPedido paraPedido(int cantidad) {
        if (!disponible) throw new ProductoNoDisponibleException(id);
        return new ItemPedido(nombre, cantidad, precio);
    }
}
