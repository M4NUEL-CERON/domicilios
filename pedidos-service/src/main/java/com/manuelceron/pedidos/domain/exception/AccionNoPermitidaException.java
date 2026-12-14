package com.manuelceron.pedidos.domain.exception;

import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.Rol;

public class AccionNoPermitidaException extends RuntimeException {

    public AccionNoPermitidaException(Rol rol, EstadoPedido destino) {
        this("Un " + rol + " no puede pasar este pedido a " + destino);
    }

    public AccionNoPermitidaException(String mensaje) {
        super(mensaje);
    }
}
