package com.manuelceron.pedidos.domain.exception;

import java.util.UUID;

/** The dish is not on this restaurant's menu, or the restaurant marked it as not available. */
public class ProductoNoDisponibleException extends RuntimeException {

    public ProductoNoDisponibleException(UUID productoId) {
        super("El producto " + productoId + " no está disponible en este restaurante");
    }
}
