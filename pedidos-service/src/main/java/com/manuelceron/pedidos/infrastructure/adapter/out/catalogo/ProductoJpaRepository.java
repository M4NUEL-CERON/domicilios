package com.manuelceron.pedidos.infrastructure.adapter.out.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface ProductoJpaRepository extends JpaRepository<ProductoJpaEntity, UUID> {
    List<ProductoJpaEntity> findByRestauranteIdOrderByNombre(UUID restauranteId);
}
