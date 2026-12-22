package com.manuelceron.seguimiento.application.port.out;

import com.manuelceron.seguimiento.domain.model.PedidoConsultado;
import reactor.core.publisher.Mono;

import java.util.UUID;

/** Asks pedidos-service for an order, as the user who made the current request. */
public interface PedidosPort {

    Mono<PedidoConsultado> buscar(UUID pedidoId);
}
