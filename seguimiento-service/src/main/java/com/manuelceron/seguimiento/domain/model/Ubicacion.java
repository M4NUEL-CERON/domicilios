package com.manuelceron.seguimiento.domain.model;

import com.manuelceron.seguimiento.domain.exception.CoordenadasInvalidasException;

import java.time.Instant;
import java.util.UUID;

/** Where the courier of an order was at a given moment. Plain Java: no Spring, no Reactor. */
public record Ubicacion(UUID pedidoId, double latitud, double longitud, Instant registradaEn) {

    public Ubicacion {
        if (pedidoId == null || registradaEn == null) {
            throw new IllegalArgumentException("pedidoId y registradaEn son obligatorios");
        }
        if (latitud < -90 || latitud > 90 || longitud < -180 || longitud > 180) {
            throw new CoordenadasInvalidasException(latitud, longitud);
        }
    }
}
