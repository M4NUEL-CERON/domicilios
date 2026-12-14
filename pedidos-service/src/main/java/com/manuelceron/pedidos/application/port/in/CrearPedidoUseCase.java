package com.manuelceron.pedidos.application.port.in;

import com.manuelceron.pedidos.domain.model.Pedido;

import java.util.List;
import java.util.UUID;

public interface CrearPedidoUseCase {

    /** The client only says which dish and how many; name and price come from the restaurant's menu. */
    record Linea(UUID productoId, int cantidad) {
    }

    Pedido crear(UUID clienteId, UUID restauranteId, List<Linea> lineas);
}
