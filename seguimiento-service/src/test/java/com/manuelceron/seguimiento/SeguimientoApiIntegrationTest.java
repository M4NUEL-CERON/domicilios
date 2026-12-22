package com.manuelceron.seguimiento;

import com.manuelceron.seguimiento.application.PedidoNoEncontradoException;
import com.manuelceron.seguimiento.application.port.out.PedidosPort;
import com.manuelceron.seguimiento.domain.model.PedidoConsultado;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

/** The whole service over HTTP with an in-memory database (H2 through R2DBC); only pedidos-service is faked. */
@SpringBootTest(properties = {
        "spring.r2dbc.url=r2dbc:h2:mem:///seguimiento;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.jwt.secret=c2VjcmV0by1kZS1wcnVlYmEtZGUtMzItYnl0ZXMtbWluaW1v",
        "app.pedidos.url=http://no-se-usa"})
@AutoConfigureWebTestClient
class SeguimientoApiIntegrationTest {

    @Autowired
    WebTestClient web;

    @MockitoBean
    PedidosPort pedidos;

    private final UUID pedidoId = UUID.randomUUID();

    private WebTestClient como(String rol) {
        return web.mutateWith(mockJwt().jwt(j -> j.claim("rol", rol)).authorities(new SimpleGrantedAuthority("ROLE_" + rol)));
    }

    private void pedidoEnEstado(String estado) {
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.just(new PedidoConsultado(pedidoId, estado)));
    }

    @Test
    void elRestauranteReportaYElClienteVeLaUltimaUbicacionEnElFlujo() {
        pedidoEnEstado("EN_CAMINO");

        como("RESTAURANTE").post().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .bodyValue(Map.of("latitud", 2.4448, "longitud", -76.6147))
                .exchange()
                .expectStatus().isCreated()
                .expectBody().jsonPath("$.latitud").isEqualTo(2.4448);

        var flujo = como("CLIENTE").get().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .exchange()
                .expectStatus().isOk()
                .returnResult(new ParameterizedTypeReference<ServerSentEvent<Map<String, Object>>>() {})
                .getResponseBody();

        StepVerifier.create(flujo.take(1))
                .assertNext(evento -> {
                    org.assertj.core.api.Assertions.assertThat(evento.event()).isEqualTo("ubicacion");
                    org.assertj.core.api.Assertions.assertThat(evento.data()).containsEntry("longitud", -76.6147);
                })
                .verifyComplete();
    }

    @Test
    void unClienteNoPuedeReportarUbicaciones() {
        como("CLIENTE").post().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .bodyValue(Map.of("latitud", 2.44, "longitud", -76.61))
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void sinTokenNoHayAcceso() {
        web.get().uri("/pedidos/{id}/ubicaciones", pedidoId).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void unPedidoQueNoVaEnCaminoResponde409ConProblemDetails() {
        pedidoEnEstado("CONFIRMADO");

        como("RESTAURANTE").post().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .bodyValue(Map.of("latitud", 2.44, "longitud", -76.61))
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.detail").value(d -> org.assertj.core.api.Assertions.assertThat((String) d).contains("EN_CAMINO"));
    }

    @Test
    void coordenadasFueraDeRangoResponden422YCamposFaltantes400() {
        pedidoEnEstado("EN_CAMINO");

        como("RESTAURANTE").post().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .bodyValue(Map.of("latitud", 95, "longitud", -76.61))
                .exchange()
                .expectStatus().isEqualTo(422);

        como("RESTAURANTE").post().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .bodyValue(Map.of("latitud", 2.44))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void seguirUnPedidoAjenoOInexistenteResponde404AntesDeAbrirElFlujo() {
        when(pedidos.buscar(pedidoId)).thenReturn(Mono.error(new PedidoNoEncontradoException(pedidoId)));

        como("CLIENTE").get().uri("/pedidos/{id}/ubicaciones", pedidoId)
                .accept(MediaType.TEXT_EVENT_STREAM, MediaType.APPLICATION_PROBLEM_JSON)
                .exchange()
                .expectStatus().isNotFound();
    }
}
