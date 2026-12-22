package com.manuelceron.seguimiento.infrastructure.adapter.out.persistence;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;
import java.util.UUID;

// explicit names: Spring Data quotes identifiers, so the case must match schema.sql exactly on every database
@Table("ubicaciones")
record UbicacionEntity(@Id @Column("id") Long id,
                       @Column("pedido_id") UUID pedidoId,
                       @Column("latitud") double latitud,
                       @Column("longitud") double longitud,
                       @Column("registrada_en") Instant registradaEn) {
}
