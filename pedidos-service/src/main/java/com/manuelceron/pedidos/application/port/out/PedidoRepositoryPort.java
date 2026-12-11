package com.manuelceron.pedidos.application.port.out;

import com.manuelceron.pedidos.domain.model.Pedido;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What the application needs from storage, in domain terms; JPA lives behind it. */
public interface PedidoRepositoryPort {
    Pedido guardar(Pedido pedido);

    Optional<Pedido> buscarPorId(UUID id);

    /** Newest first, items included. */
    List<Pedido> buscarPorCliente(UUID clienteId);

    /** Newest first, items included. */
    List<Pedido> buscarPorRestaurante(UUID restauranteId);
}
