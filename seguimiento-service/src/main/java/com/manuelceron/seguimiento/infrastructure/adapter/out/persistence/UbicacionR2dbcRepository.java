package com.manuelceron.seguimiento.infrastructure.adapter.out.persistence;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

import java.util.UUID;

interface UbicacionR2dbcRepository extends ReactiveCrudRepository<UbicacionEntity, Long> {

    // served by the index (pedido_id, registrada_en DESC) in schema.sql
    Mono<UbicacionEntity> findFirstByPedidoIdOrderByRegistradaEnDesc(UUID pedidoId);
}
