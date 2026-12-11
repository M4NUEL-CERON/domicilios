package com.manuelceron.pedidos.application.port.in;

import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.Pedido;

import java.util.List;
import java.util.UUID;

public interface ConsultarPedidosUseCase {
    /** Only the order's client or restaurant can see it; for anyone else it does not exist. */
    Pedido buscarPorId(UUID pedidoId, Actor actor);

    /** A client gets its orders; a restaurant gets the orders it received. */
    List<Pedido> listar(Actor actor);
}
