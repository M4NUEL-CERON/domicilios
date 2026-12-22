package com.manuelceron.seguimiento.infrastructure.adapter.out.persistence;

import com.manuelceron.seguimiento.application.port.out.UbicacionesRepositoryPort;
import com.manuelceron.seguimiento.domain.model.Ubicacion;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
class UbicacionesPersistenceAdapter implements UbicacionesRepositoryPort {

    private final UbicacionR2dbcRepository repository;

    UbicacionesPersistenceAdapter(UbicacionR2dbcRepository repository) {
        this.repository = repository;
    }

    @Override
    public Mono<Ubicacion> guardar(Ubicacion u) {
        return repository.save(new UbicacionEntity(null, u.pedidoId(), u.latitud(), u.longitud(), u.registradaEn()))
                .map(UbicacionesPersistenceAdapter::aDominio);
    }

    @Override
    public Mono<Ubicacion> ultima(UUID pedidoId) {
        return repository.findFirstByPedidoIdOrderByRegistradaEnDesc(pedidoId).map(UbicacionesPersistenceAdapter::aDominio);
    }

    private static Ubicacion aDominio(UbicacionEntity e) {
        return new Ubicacion(e.pedidoId(), e.latitud(), e.longitud(), e.registradaEn());
    }
}
