package com.manuelceron.seguimiento.domain.model;

import java.util.UUID;

/** What this service needs to know about an order owned by pedidos-service. */
public record PedidoConsultado(UUID id, String estado) {

    /** Only an order that left the restaurant has a courier to follow. */
    public boolean admiteUbicaciones() {
        return "EN_CAMINO".equals(estado);
    }
}
