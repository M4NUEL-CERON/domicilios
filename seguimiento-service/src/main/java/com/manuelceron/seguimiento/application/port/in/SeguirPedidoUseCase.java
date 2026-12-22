package com.manuelceron.seguimiento.application.port.in;

import com.manuelceron.seguimiento.domain.model.Ubicacion;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

public interface SeguirPedidoUseCase {

    /**
     * Checks access first (the Mono fails with 404/403 before any response is sent), then gives the last known
     * location followed by every new one. The stream never completes on its own.
     */
    Mono<Flux<Ubicacion>> seguir(UUID pedidoId);
}
