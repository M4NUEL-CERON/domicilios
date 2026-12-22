package com.manuelceron.seguimiento.application.service;

import com.manuelceron.seguimiento.application.port.in.RegistrarUbicacionUseCase;
import com.manuelceron.seguimiento.application.port.in.SeguirPedidoUseCase;
import com.manuelceron.seguimiento.application.port.out.PedidosPort;
import com.manuelceron.seguimiento.application.port.out.UbicacionesEnVivoPort;
import com.manuelceron.seguimiento.application.port.out.UbicacionesRepositoryPort;
import com.manuelceron.seguimiento.domain.exception.PedidoNoEnCaminoException;
import com.manuelceron.seguimiento.domain.model.Ubicacion;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.util.UUID;

@Service
class SeguimientoService implements RegistrarUbicacionUseCase, SeguirPedidoUseCase {

    private final PedidosPort pedidos;
    private final UbicacionesRepositoryPort ubicaciones;
    private final UbicacionesEnVivoPort enVivo;
    private final Clock clock;

    SeguimientoService(PedidosPort pedidos, UbicacionesRepositoryPort ubicaciones, UbicacionesEnVivoPort enVivo,
                       Clock clock) {
        this.pedidos = pedidos;
        this.ubicaciones = ubicaciones;
        this.enVivo = enVivo;
        this.clock = clock;
    }

    @Override
    public Mono<Ubicacion> registrar(UUID pedidoId, double latitud, double longitud) {
        // pedidos-service decides if the caller owns the order (404/403); we only check its state
        return pedidos.buscar(pedidoId)
                .flatMap(pedido -> pedido.admiteUbicaciones()
                        ? Mono.just(new Ubicacion(pedidoId, latitud, longitud, clock.instant()))
                        : Mono.error(new PedidoNoEnCaminoException(pedidoId, pedido.estado())))
                .flatMap(ubicaciones::guardar)
                // published only after it is saved: a follower never sees a location the database lost
                .doOnNext(enVivo::publicar);
    }

    @Override
    public Mono<Flux<Ubicacion>> seguir(UUID pedidoId) {
        // shortcut: a location saved between reading the last one and subscribing to the live feed is skipped;
        // harmless here (the next one arrives seconds later); use a sequence number if every point mattered
        return pedidos.buscar(pedidoId)
                .map(pedido -> Flux.concat(ubicaciones.ultima(pedidoId), enVivo.escuchar(pedidoId)));
    }
}
