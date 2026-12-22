package com.manuelceron.seguimiento.application.port.in;

import com.manuelceron.seguimiento.domain.model.Ubicacion;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface RegistrarUbicacionUseCase {

    Mono<Ubicacion> registrar(UUID pedidoId, double latitud, double longitud);
}
