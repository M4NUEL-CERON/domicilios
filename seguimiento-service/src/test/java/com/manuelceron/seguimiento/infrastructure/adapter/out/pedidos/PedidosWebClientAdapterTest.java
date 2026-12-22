package com.manuelceron.seguimiento.infrastructure.adapter.out.pedidos;

import com.manuelceron.seguimiento.application.AccesoAlPedidoDenegadoException;
import com.manuelceron.seguimiento.application.PedidoNoEncontradoException;
import com.manuelceron.seguimiento.application.PedidosNoDisponibleException;
import com.manuelceron.seguimiento.domain.model.PedidoConsultado;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** No server: an ExchangeFunction stands in for pedidos-service and records what the adapter sent. */
class PedidosWebClientAdapterTest {

    private final UUID pedidoId = UUID.randomUUID();
    private final List<ClientRequest> enviadas = new ArrayList<>();

    private PedidosWebClientAdapter adapterQueResponde(ExchangeFunction pedidosService) {
        ExchangeFunction registrando = req -> {
            enviadas.add(req);
            return pedidosService.exchange(req);
        };
        return new PedidosWebClientAdapter(WebClient.builder().exchangeFunction(registrando),
                "http://pedidos", Duration.ofMillis(300));
    }

    private Mono<PedidoConsultado> comoUsuario(Mono<PedidoConsultado> llamada) {
        Jwt jwt = Jwt.withTokenValue("token-del-cliente").header("alg", "HS256").subject("u1").build();
        return llamada.contextWrite(ReactiveSecurityContextHolder.withAuthentication(new JwtAuthenticationToken(jwt)));
    }

    private static Mono<ClientResponse> json(String body) {
        return Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE).body(body).build());
    }

    @Test
    void reenviaElTokenDelUsuarioALPedidosService() {
        var adapter = adapterQueResponde(req -> json("{\"id\":\"" + pedidoId + "\",\"estado\":\"EN_CAMINO\",\"total\":10}"));

        StepVerifier.create(comoUsuario(adapter.buscar(pedidoId)))
                .expectNext(new PedidoConsultado(pedidoId, "EN_CAMINO"))
                .verifyComplete();

        assertThat(enviadas).singleElement().satisfies(req -> {
            assertThat(req.url().toString()).isEqualTo("http://pedidos/pedidos/" + pedidoId);
            assertThat(req.headers().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer token-del-cliente");
        });
    }

    @Test
    void un404Y403SeTraducenSinReintentar() {
        var noExiste = adapterQueResponde(req -> Mono.just(ClientResponse.create(HttpStatus.NOT_FOUND).build()));
        StepVerifier.create(comoUsuario(noExiste.buscar(pedidoId))).verifyError(PedidoNoEncontradoException.class);
        assertThat(enviadas).hasSize(1);

        var ajeno = adapterQueResponde(req -> Mono.just(ClientResponse.create(HttpStatus.FORBIDDEN).build()));
        StepVerifier.create(comoUsuario(ajeno.buscar(pedidoId))).verifyError(AccesoAlPedidoDenegadoException.class);
    }

    @Test
    void reintentaUnaVezYLuegoDiceQuePedidosNoEstaDisponible() {
        AtomicInteger intentos = new AtomicInteger();
        var caido = adapterQueResponde(req -> {
            intentos.incrementAndGet();
            return Mono.just(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build());
        });

        StepVerifier.create(comoUsuario(caido.buscar(pedidoId))).verifyError(PedidosNoDisponibleException.class);
        assertThat(intentos).hasValue(2);
    }

    @Test
    void unaRespuestaLentaCortaPorTimeout() {
        var lento = adapterQueResponde(req -> json("{}").delayElement(Duration.ofSeconds(5)));

        StepVerifier.create(comoUsuario(lento.buscar(pedidoId))).verifyError(PedidosNoDisponibleException.class);
    }
}
