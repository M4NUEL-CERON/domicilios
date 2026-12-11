package com.manuelceron.pedidos.infrastructure.adapter.out.persistence;

import com.manuelceron.pedidos.application.port.out.PedidoRepositoryPort;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Implements the output port with Spring Data JPA and maps entity <-> domain. */
@Component
class PedidoPersistenceAdapter implements PedidoRepositoryPort {

    private final PedidoJpaRepository jpa;

    PedidoPersistenceAdapter(PedidoJpaRepository jpa) {
        this.jpa = jpa;
    }

    /**
     * Items never change after creation, so an existing order only updates its state.
     * Inside the service transaction findById returns the entity already loaded, with the version it was
     * read at, so a concurrent change ends in an optimistic lock conflict instead of a lost update.
     */
    @Override
    public Pedido guardar(Pedido pedido) {
        PedidoJpaEntity entity = jpa.findById(pedido.id()).orElseGet(() -> nuevaEntidad(pedido));
        entity.estado = pedido.estado();
        return aDominio(jpa.save(entity));
    }

    @Override
    public Optional<Pedido> buscarPorId(UUID id) {
        return jpa.findWithItemsById(id).map(PedidoPersistenceAdapter::aDominio);
    }

    @Override
    public List<Pedido> buscarPorCliente(UUID clienteId) {
        return jpa.findByClienteIdOrderByCreadoEnDesc(clienteId).stream().map(PedidoPersistenceAdapter::aDominio).toList();
    }

    @Override
    public List<Pedido> buscarPorRestaurante(UUID restauranteId) {
        return jpa.findByRestauranteIdOrderByCreadoEnDesc(restauranteId).stream().map(PedidoPersistenceAdapter::aDominio).toList();
    }

    private static PedidoJpaEntity nuevaEntidad(Pedido p) {
        List<ItemPedidoEmbeddable> items = p.items().stream()
                .map(i -> new ItemPedidoEmbeddable(i.plato(), i.cantidad(), i.precioUnitario()))
                .toList();
        return new PedidoJpaEntity(p.id(), p.clienteId(), p.restauranteId(), p.estado(), p.creadoEn(), items);
    }

    private static Pedido aDominio(PedidoJpaEntity e) {
        List<ItemPedido> items = e.items.stream()
                .map(i -> new ItemPedido(i.plato(), i.cantidad(), i.precioUnitario()))
                .toList();
        return Pedido.reconstruir(e.id, e.clienteId, e.restauranteId, items, e.estado, e.creadoEn);
    }
}
