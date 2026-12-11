package com.manuelceron.pedidos.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface PedidoJpaRepository extends JpaRepository<PedidoJpaEntity, UUID> {

    // the entity graph fetches the items in the same query (LEFT JOIN) instead of one extra query per order (N+1)
    @EntityGraph(attributePaths = "items")
    List<PedidoJpaEntity> findByClienteIdOrderByCreadoEnDesc(UUID clienteId);

    @EntityGraph(attributePaths = "items")
    List<PedidoJpaEntity> findByRestauranteIdOrderByCreadoEnDesc(UUID restauranteId);

    @EntityGraph(attributePaths = "items")
    Optional<PedidoJpaEntity> findWithItemsById(UUID id);
}
