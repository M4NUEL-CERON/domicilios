package com.manuelceron.seguimiento.domain.exception;

import java.util.UUID;

public class PedidoNoEnCaminoException extends RuntimeException {

    public PedidoNoEnCaminoException(UUID pedidoId, String estado) {
        super("El pedido " + pedidoId + " está " + estado + ": solo un pedido EN_CAMINO recibe ubicaciones");
    }
}
