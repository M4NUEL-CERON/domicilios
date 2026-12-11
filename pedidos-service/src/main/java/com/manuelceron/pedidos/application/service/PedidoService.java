package com.manuelceron.pedidos.application.service;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.ConsultarPedidosUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.application.port.out.PedidoRepositoryPort;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the use cases: loads, asks the domain to decide, saves.
 * Pragmatic choice: this layer may use Spring's @Service/@Transactional; the domain may not.
 */
@Service
public class PedidoService implements CrearPedidoUseCase, CambiarEstadoPedidoUseCase, ConsultarPedidosUseCase {

    private final PedidoRepositoryPort pedidos;
    private final Clock clock;

    public PedidoService(PedidoRepositoryPort pedidos, Clock clock) {
        this.pedidos = pedidos;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Pedido crear(UUID clienteId, UUID restauranteId, List<ItemPedido> items) {
        return pedidos.guardar(Pedido.crear(clienteId, restauranteId, items, clock.instant()));
    }

    // load + change + save in ONE transaction: the JPA @Version check turns a concurrent change into a conflict
    @Override
    @Transactional
    public Pedido cambiarEstado(UUID pedidoId, EstadoPedido destino) {
        Pedido pedido = buscarPorId(pedidoId);
        pedido.cambiarEstado(destino);
        return pedidos.guardar(pedido);
    }

    @Override
    @Transactional(readOnly = true)
    public Pedido buscarPorId(UUID pedidoId) {
        return pedidos.buscarPorId(pedidoId).orElseThrow(() -> new PedidoNoEncontradoException(pedidoId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Pedido> listarPorCliente(UUID clienteId) {
        return pedidos.buscarPorCliente(clienteId);
    }
}
