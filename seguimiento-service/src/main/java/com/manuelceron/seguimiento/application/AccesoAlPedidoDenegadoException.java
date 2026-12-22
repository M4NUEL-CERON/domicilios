package com.manuelceron.seguimiento.application;

import java.util.UUID;

/** pedidos-service answered 403: the caller is logged in but the order is not theirs. */
public class AccesoAlPedidoDenegadoException extends RuntimeException {

    public AccesoAlPedidoDenegadoException(UUID pedidoId) {
        super("No tienes acceso al pedido " + pedidoId);
    }
}
