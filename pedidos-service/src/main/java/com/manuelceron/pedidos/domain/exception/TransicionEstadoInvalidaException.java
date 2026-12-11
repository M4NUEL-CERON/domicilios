package com.manuelceron.pedidos.domain.exception;

import com.manuelceron.pedidos.domain.model.EstadoPedido;

public class TransicionEstadoInvalidaException extends RuntimeException {

    public TransicionEstadoInvalidaException(EstadoPedido desde, EstadoPedido hacia) {
        super("Un pedido " + desde + " no puede pasar a " + hacia);
    }
}
