package com.manuelceron.seguimiento.application.service;

import com.manuelceron.seguimiento.application.PedidoNoEncontradoException;
import com.manuelceron.seguimiento.application.port.out.PedidosPort;
import com.manuelceron.seguimiento.application.port.out.UbicacionesEnVivoPort;
import com.manuelceron.seguimiento.application.port.out.UbicacionesRepositoryPort;
import com.manuelceron.seguimiento.domain.exception.PedidoNoEnCaminoException;
import com.manuelceron.seguimiento.domain.model.PedidoConsultado;
import com.manuelceron.seguimiento.domain.model.Ubicacion;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SeguimientoServiceTest {

    private static final Instant AHORA = Instant.parse("2026-12-22T18:00:00Z");
    private final UUID pedidoId = UUID.randomUUID();

    private final PedidosPort pedidos = mock(PedidosPort.class);
    private final UbicacionesRepositoryPort repositorio = mock(UbicacionesRepositoryPort.class);
    private final UbicacionesEnVivoPort enVivo = mock(UbicacionesEnVivoPort.class);
    private final SeguimientoService service =
            new SeguimientoService(pedidos, repositorio, enVivo, Clock.fixed(AHORA, ZoneOffset.UTC));

    @Test
    void guardaYPublicaLaUbicacionDeUnPedidoEnCamino() {
        Ubicacion esperada = new Ubicacion(pedidoId, 2.44, -76.61, AHORA);
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.just(new PedidoConsultado(pedidoId, "EN_CAMINO")));
        when(repositorio.guardar(esperada)).thenReturn(Mono.just(esperada));

        StepVerifier.create(service.registrar(pedidoId, 2.44, -76.61)).expectNext(esperada).verifyComplete();

        verify(enVivo).publicar(esperada);
    }

    @Test
    void noGuardaNadaSiElPedidoNoVaEnCamino() {
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.just(new PedidoConsultado(pedidoId, "CONFIRMADO")));

        StepVerifier.create(service.registrar(pedidoId, 2.44, -76.61)).verifyError(PedidoNoEnCaminoException.class);

        verify(repositorio, never()).guardar(any());
        verify(enVivo, never()).publicar(any());
    }

    @Test
    void noPublicaSiLaBaseDeDatosFalla() {
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.just(new PedidoConsultado(pedidoId, "EN_CAMINO")));
        when(repositorio.guardar(any())).thenReturn(Mono.error(new IllegalStateException("BD caída")));

        StepVerifier.create(service.registrar(pedidoId, 2.44, -76.61)).verifyError(IllegalStateException.class);

        verify(enVivo, never()).publicar(any());
    }

    @Test
    void seguirEmiteLaUltimaUbicacionYLuegoLasNuevas() {
        Ubicacion ultima = new Ubicacion(pedidoId, 2.44, -76.61, AHORA);
        Ubicacion nueva = new Ubicacion(pedidoId, 2.45, -76.60, AHORA.plusSeconds(5));
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.just(new PedidoConsultado(pedidoId, "EN_CAMINO")));
        when(repositorio.ultima(pedidoId)).thenReturn(Mono.just(ultima));
        when(enVivo.escuchar(pedidoId)).thenReturn(Flux.just(nueva));

        StepVerifier.create(service.seguir(pedidoId).flatMapMany(f -> f)).expectNext(ultima, nueva).verifyComplete();
    }

    @Test
    void seguirFallaAntesDeAbrirElFlujoSiNoPuedeVerElPedido() {
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.error(new PedidoNoEncontradoException(pedidoId)));

        StepVerifier.create(service.seguir(pedidoId)).verifyError(PedidoNoEncontradoException.class);

        verify(enVivo, never()).escuchar(any());
    }
}
