package com.manuelceron.pedidos.application.port.in;

import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;

import java.util.List;
import java.util.UUID;

public interface CrearPedidoUseCase {
    Pedido crear(UUID clienteId, UUID restauranteId, List<ItemPedido> items);
}
