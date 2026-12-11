package com.manuelceron.pedidos.infrastructure.adapter.out.persistence;

import com.manuelceron.pedidos.domain.model.EstadoPedido;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Database shape of an order. Kept apart from the domain Pedido so the domain never depends on JPA. */
@Entity
@Table(name = "pedidos")
class PedidoJpaEntity {

    @Id
    UUID id;
    UUID clienteId;
    UUID restauranteId;
    @Enumerated(EnumType.STRING)
    EstadoPedido estado;
    Instant creadoEn;

    // optimistic lock: UPDATE ... WHERE version = ? fails if someone else changed the row first
    @Version
    Long version;

    // lazy by default: reading items of N orders one by one is the N+1 problem, see PedidoJpaRepository
    @ElementCollection
    @CollectionTable(name = "items_pedido", joinColumns = @JoinColumn(name = "pedido_id"))
    @OrderColumn(name = "linea")
    List<ItemPedidoEmbeddable> items = new ArrayList<>();

    protected PedidoJpaEntity() {
    }

    PedidoJpaEntity(UUID id, UUID clienteId, UUID restauranteId, EstadoPedido estado, Instant creadoEn,
                    List<ItemPedidoEmbeddable> items) {
        this.id = id;
        this.clienteId = clienteId;
        this.restauranteId = restauranteId;
        this.estado = estado;
        this.creadoEn = creadoEn;
        this.items = new ArrayList<>(items);
    }
}
