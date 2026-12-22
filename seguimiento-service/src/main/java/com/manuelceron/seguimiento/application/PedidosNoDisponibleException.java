package com.manuelceron.seguimiento.application;

/** pedidos-service did not answer in time or failed: we cannot check the order, so we refuse (fail closed). */
public class PedidosNoDisponibleException extends RuntimeException {

    public PedidosNoDisponibleException(Throwable causa) {
        super("pedidos-service no respondió; inténtalo de nuevo", causa);
    }
}
