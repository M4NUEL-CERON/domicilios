package com.manuelceron.seguimiento.application.port.out;

import com.manuelceron.seguimiento.domain.model.Ubicacion;
import reactor.core.publisher.Flux;

import java.util.UUID;

public interface UbicacionesEnVivoPort {

    void publicar(Ubicacion ubicacion);

    Flux<Ubicacion> escuchar(UUID pedidoId);
}
