package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.ConsultarPedidosUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.domain.model.Pedido;
import com.manuelceron.pedidos.infrastructure.adapter.in.rest.PedidoDtos.CambiarEstadoRequest;
import com.manuelceron.pedidos.infrastructure.adapter.in.rest.PedidoDtos.CrearPedidoRequest;
import com.manuelceron.pedidos.infrastructure.adapter.in.rest.PedidoDtos.LineaDto;
import com.manuelceron.pedidos.infrastructure.adapter.in.rest.PedidoDtos.PedidoResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Input adapter: translates HTTP + the caller's token into use case calls. It only knows the input ports. */
@RestController
@RequestMapping("/pedidos")
class PedidoController {

    private final CrearPedidoUseCase crearPedido;
    private final CambiarEstadoPedidoUseCase cambiarEstado;
    private final ConsultarPedidosUseCase consultarPedidos;

    PedidoController(CrearPedidoUseCase crearPedido, CambiarEstadoPedidoUseCase cambiarEstado,
                     ConsultarPedidosUseCase consultarPedidos) {
        this.crearPedido = crearPedido;
        this.cambiarEstado = cambiarEstado;
        this.consultarPedidos = consultarPedidos;
    }

    @PostMapping
    ResponseEntity<PedidoResponse> crear(@Valid @RequestBody CrearPedidoRequest req, JwtAuthenticationToken auth) {
        Pedido pedido = crearPedido.crear(ActorDelToken.de(auth).id(), req.restauranteId(),
                req.items().stream().map(LineaDto::aCasoDeUso).toList());
        return ResponseEntity.created(URI.create("/pedidos/" + pedido.id())).body(PedidoResponse.desde(pedido));
    }

    @GetMapping("/{id}")
    PedidoResponse buscar(@PathVariable UUID id, JwtAuthenticationToken auth) {
        return PedidoResponse.desde(consultarPedidos.buscarPorId(id, ActorDelToken.de(auth)));
    }

    @GetMapping
    List<PedidoResponse> listar(JwtAuthenticationToken auth) {
        return consultarPedidos.listar(ActorDelToken.de(auth)).stream().map(PedidoResponse::desde).toList();
    }

    @PatchMapping("/{id}/estado")
    PedidoResponse cambiarEstado(@PathVariable UUID id, @Valid @RequestBody CambiarEstadoRequest req,
                                 JwtAuthenticationToken auth) {
        return PedidoResponse.desde(cambiarEstado.cambiarEstado(id, req.estado(), ActorDelToken.de(auth)));
    }
}
