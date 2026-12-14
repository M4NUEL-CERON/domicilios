package com.manuelceron.pedidos.application.service;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.ConsultarPedidosUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.application.port.out.CatalogoPort;
import com.manuelceron.pedidos.application.port.out.EventosPedidoPort;
import com.manuelceron.pedidos.application.port.out.PedidoRepositoryPort;
import com.manuelceron.pedidos.domain.event.EventoPedido;
import com.manuelceron.pedidos.domain.exception.ProductoNoDisponibleException;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import com.manuelceron.pedidos.domain.model.Producto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orchestrates the use cases: loads, asks the domain to decide, saves.
 * Pragmatic choice: this layer may use Spring's @Service/@Transactional; the domain may not.
 */
@Service
public class PedidoService implements CrearPedidoUseCase, CambiarEstadoPedidoUseCase, ConsultarPedidosUseCase {

    private final PedidoRepositoryPort pedidos;
    private final EventosPedidoPort eventos;
    private final CatalogoPort catalogo;
    private final Clock clock;

    public PedidoService(PedidoRepositoryPort pedidos, EventosPedidoPort eventos, CatalogoPort catalogo, Clock clock) {
        this.pedidos = pedidos;
        this.eventos = eventos;
        this.catalogo = catalogo;
        this.clock = clock;
    }

    /** Name and price come from the menu, never from the client; a dish of another restaurant is "not available". */
    @Override
    @Transactional
    public Pedido crear(UUID clienteId, UUID restauranteId, List<Linea> lineas) {
        Map<UUID, Producto> menu = catalogo.productosDe(restauranteId).stream()
                .collect(Collectors.toMap(Producto::id, Function.identity()));
        List<ItemPedido> items = lineas.stream().map(linea -> {
            Producto producto = menu.get(linea.productoId());
            if (producto == null) throw new ProductoNoDisponibleException(linea.productoId());
            return producto.paraPedido(linea.cantidad());
        }).toList();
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
