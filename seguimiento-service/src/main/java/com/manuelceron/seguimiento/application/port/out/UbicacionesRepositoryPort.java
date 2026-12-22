package com.manuelceron.seguimiento.application.port.out;

import com.manuelceron.seguimiento.domain.model.Ubicacion;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface UbicacionesRepositoryPort {

    Mono<Ubicacion> guardar(Ubicacion ubicacion);

    Mono<Ubicacion> ultima(UUID pedidoId);
}
