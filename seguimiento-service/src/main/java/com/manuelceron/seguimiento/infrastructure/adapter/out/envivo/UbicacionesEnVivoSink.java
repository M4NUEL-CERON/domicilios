package com.manuelceron.seguimiento.infrastructure.adapter.out.envivo;

import com.manuelceron.seguimiento.application.port.out.UbicacionesEnVivoPort;
import com.manuelceron.seguimiento.domain.model.Ubicacion;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.UUID;

/**
 * One hot stream of every new location; each follower filters its own order.
 * shortcut: in memory, so it only works with ONE instance of the service; with several, publish through
 * Redis Pub/Sub (or Kafka) so a location saved on instance A reaches a follower connected to instance B.
 */
@Component
class UbicacionesEnVivoSink implements UbicacionesEnVivoPort {

    // best effort: a slow follower drops points instead of slowing down everyone else
    private final Sinks.Many<Ubicacion> sink = Sinks.many().multicast().directBestEffort();

    @Override
    public void publicar(Ubicacion ubicacion) {
        // emitNext would throw if two requests emit at the same instant; this retries the busy case briefly
        sink.emitNext(ubicacion, Sinks.EmitFailureHandler.busyLooping(java.time.Duration.ofMillis(50)));
    }

    @Override
    public Flux<Ubicacion> escuchar(UUID pedidoId) {
        return sink.asFlux().filter(u -> u.pedidoId().equals(pedidoId));
    }
}
