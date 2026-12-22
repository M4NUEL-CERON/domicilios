package com.manuelceron.seguimiento.application;

import java.util.UUID;

/** pedidos-service answered 404: the order does not exist or the caller may not see it. */
public class PedidoNoEncontradoException extends RuntimeException {

    public PedidoNoEncontradoException(UUID pedidoId) {
        super("No existe el pedido " + pedidoId);
    }
}
