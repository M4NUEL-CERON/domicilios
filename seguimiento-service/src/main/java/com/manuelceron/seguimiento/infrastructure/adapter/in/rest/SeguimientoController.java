package com.manuelceron.seguimiento.infrastructure.adapter.in.rest;

import com.manuelceron.seguimiento.application.port.in.RegistrarUbicacionUseCase;
import com.manuelceron.seguimiento.application.port.in.SeguirPedidoUseCase;
import com.manuelceron.seguimiento.domain.model.Ubicacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/pedidos/{pedidoId}/ubicaciones")
class SeguimientoController {

    private final RegistrarUbicacionUseCase registrar;
    private final SeguirPedidoUseCase seguir;

    SeguimientoController(RegistrarUbicacionUseCase registrar, SeguirPedidoUseCase seguir) {
        this.registrar = registrar;
        this.seguir = seguir;
    }

    // Double, not double: a missing field must fail @NotNull instead of silently becoming 0,0
    record UbicacionRequest(@NotNull Double latitud, @NotNull Double longitud) {
    }

    record UbicacionResponse(UUID pedidoId, double latitud, double longitud, Instant registradaEn) {

        static UbicacionResponse desde(Ubicacion u) {
            return new UbicacionResponse(u.pedidoId(), u.latitud(), u.longitud(), u.registradaEn());
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Mono<UbicacionResponse> registrar(@PathVariable UUID pedidoId, @Valid @RequestBody UbicacionRequest req) {
        return registrar.registrar(pedidoId, req.latitud(), req.longitud()).map(UbicacionResponse::desde);
    }

    /** Server-Sent Events: plain HTTP, the browser's EventSource reconnects by itself. */
    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    // Mono first: a 404/403 is answered as problem+json before the event stream starts
    Mono<ResponseEntity<Flux<ServerSentEvent<UbicacionResponse>>>> seguir(@PathVariable UUID pedidoId) {
        return seguir.seguir(pedidoId).map(flujo -> ResponseEntity.ok().contentType(MediaType.TEXT_EVENT_STREAM).body(flujo
                .map(u -> ServerSentEvent.builder(UbicacionResponse.desde(u)).event("ubicacion").build())
                // a comment every 15 s keeps proxies and load balancers from closing an idle connection
                .mergeWith(Flux.interval(LATIDO).map(i -> ServerSentEvent.<UbicacionResponse>builder().comment("latido").build()))));
    }

    private static final Duration LATIDO = Duration.ofSeconds(15);
}
