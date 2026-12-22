package com.manuelceron.seguimiento.infrastructure.adapter.out.pedidos;

import com.manuelceron.seguimiento.application.AccesoAlPedidoDenegadoException;
import com.manuelceron.seguimiento.application.PedidoNoEncontradoException;
import com.manuelceron.seguimiento.application.PedidosNoDisponibleException;
import com.manuelceron.seguimiento.application.port.out.PedidosPort;
import com.manuelceron.seguimiento.domain.model.PedidoConsultado;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.util.UUID;

/**
 * Calls GET /pedidos/{id} on pedidos-service with the caller's own token, so pedidos-service applies its
 * ownership rules (a client sees only their orders, a restaurant only its own). No service account, no
 * second copy of those rules here.
 */
@Component
class PedidosWebClientAdapter implements PedidosPort {

    private final WebClient webClient;
    private final Duration timeout;

    PedidosWebClientAdapter(WebClient.Builder builder,
                            @Value("${app.pedidos.url}") String url,
                            @Value("${app.pedidos.timeout:2s}") Duration timeout) {
        this.webClient = builder.baseUrl(url).build();
        this.timeout = timeout;
    }

    @Override
    public Mono<PedidoConsultado> buscar(UUID pedidoId) {
        // the token travels in the Reactor context, not in a ThreadLocal: one request may hop between threads
        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ((JwtAuthenticationToken) ctx.getAuthentication()).getToken().getTokenValue())
                .flatMap(token -> webClient.get()
                        .uri("/pedidos/{id}", pedidoId)
                        .headers(h -> h.setBearerAuth(token))
                        .retrieve()
                        .onStatus(s -> s.value() == HttpStatus.NOT_FOUND.value(),
                                r -> Mono.error(new PedidoNoEncontradoException(pedidoId)))
                        .onStatus(s -> s.value() == HttpStatus.FORBIDDEN.value(),
                                r -> Mono.error(new AccesoAlPedidoDenegadoException(pedidoId)))
                        .bodyToMono(PedidoConsultado.class)
                        .timeout(timeout)
                        // one retry for a blip on a GET (safe to repeat); never retry an answer like 404
                        .retryWhen(Retry.backoff(1, Duration.ofMillis(200)).filter(PedidosWebClientAdapter::transitorio)))
                .onErrorMap(PedidosWebClientAdapter::transitorio, PedidosNoDisponibleException::new);
    }

    private static boolean transitorio(Throwable e) {
        return !(e instanceof PedidoNoEncontradoException || e instanceof AccesoAlPedidoDenegadoException);
    }
}
