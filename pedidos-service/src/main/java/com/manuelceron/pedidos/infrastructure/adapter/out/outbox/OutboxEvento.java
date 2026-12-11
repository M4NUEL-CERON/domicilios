package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_eventos")
class OutboxEvento {

    @Id
    UUID id;
    UUID agregadoId;
    String tipo;
    @JdbcTypeCode(SqlTypes.JSON)
    String payload;
    Instant creadoEn;
    Instant publicadoEn;

    protected OutboxEvento() {
    }

    OutboxEvento(UUID id, UUID agregadoId, String tipo, String payload, Instant creadoEn) {
        this.id = id;
        this.agregadoId = agregadoId;
        this.tipo = tipo;
        this.payload = payload;
        this.creadoEn = creadoEn;
    }
}
