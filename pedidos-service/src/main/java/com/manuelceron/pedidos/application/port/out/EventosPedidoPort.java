package com.manuelceron.pedidos.application.port.out;

import com.manuelceron.pedidos.domain.event.EventoPedido;

/**
 * Records an event for other services. The implementation must join the caller's transaction,
 * so the event is saved if and only if the order change is saved (outbox pattern).
 */
public interface EventosPedidoPort {
    void registrar(EventoPedido evento);
}
