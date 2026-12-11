package com.manuelceron.pedidos.application.service;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.ConsultarPedidosUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.application.port.out.EventosPedidoPort;
import com.manuelceron.pedidos.application.port.out.PedidoRepositoryPort;
import com.manuelceron.pedidos.domain.event.EventoPedido;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the use cases: loads, asks the domain to decide, saves.
 * Pragmatic choice: this layer may use Spring's @Service/@Transactional; the domain may not.
 */
@Service
public class PedidoService implements CrearPedidoUseCase, CambiarEstadoPedidoUseCase, ConsultarPedidosUseCase {

    private final PedidoRepositoryPort pedidos;
    private final EventosPedidoPort eventos;
    private final Clock clock;

    public PedidoService(PedidoRepositoryPort pedidos, EventosPedidoPort eventos, Clock clock) {
        this.pedidos = pedidos;
        this.eventos = eventos;
        this.clock = clock;
    }

    // shortcut: restauranteId is not checked against existing restaurants; the dish catalog (week 4) will do it
    @Override
    @Transactional
    public Pedido crear(UUID clienteId, UUID restauranteId, List<ItemPedido> items) {
        Instant ahora = clock.instant();
        Pedido pedido = pedidos.guardar(Pedido.crear(clienteId, restauranteId, items, ahora));
        eventos.registrar(EventoPedido.creado(pedido, ahora)); // same transaction: both rows or none
        return pedido;
    }

    // load + change + save in ONE transaction: the JPA @Version check turns a concurrent change into a conflict
    @Override
    @Transactional
    public Pedido cambiarEstado(UUID pedidoId, EstadoPedido destino, Actor actor) {
        Pedido pedido = buscarPorId(pedidoId, actor);
        pedido.cambiarEstado(destino, actor);
        Pedido guardado = pedidos.guardar(pedido);
        eventos.registrar(EventoPedido.estadoCambiado(guardado, clock.instant()));
        return guardado;
    }

    @Override
    @Transactional(readOnly = true)
    public Pedido buscarPorId(UUID pedidoId, Actor actor) {
        // 404 rather than 403 for strangers, so ids of other people's orders cannot be probed
        return pedidos.buscarPorId(pedidoId)
                .filter(pedido -> pedido.participa(actor))
                .orElseThrow(() -> new PedidoNoEncontradoException(pedidoId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Pedido> listar(Actor actor) {
        return switch (actor.rol()) {
            case CLIENTE -> pedidos.buscarPorCliente(actor.id());
            case RESTAURANTE -> pedidos.buscarPorRestaurante(actor.id());
        };
    }
}
