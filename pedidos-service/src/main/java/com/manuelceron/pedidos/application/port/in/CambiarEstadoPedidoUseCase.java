package com.manuelceron.pedidos.application.port.in;

import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.Pedido;

import java.util.UUID;

public interface CambiarEstadoPedidoUseCase {
    Pedido cambiarEstado(UUID pedidoId, EstadoPedido destino, Actor actor);
}
