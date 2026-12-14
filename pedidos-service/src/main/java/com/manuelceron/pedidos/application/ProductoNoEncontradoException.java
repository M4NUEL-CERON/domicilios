package com.manuelceron.pedidos.application;

import java.util.UUID;

public class ProductoNoEncontradoException extends RuntimeException {

    public ProductoNoEncontradoException(UUID id) {
        super("No existe el producto " + id);
    }
}
