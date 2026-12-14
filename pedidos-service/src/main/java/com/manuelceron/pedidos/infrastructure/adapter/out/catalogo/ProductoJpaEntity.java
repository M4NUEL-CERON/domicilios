package com.manuelceron.pedidos.infrastructure.adapter.out.catalogo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "productos")
class ProductoJpaEntity {

    @Id
    UUID id;
    UUID restauranteId;
    String nombre;
    BigDecimal precio;
    boolean disponible;

    protected ProductoJpaEntity() {
    }

    ProductoJpaEntity(UUID id, UUID restauranteId) {
        this.id = id;
        this.restauranteId = restauranteId;
    }
}
