package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.ConsultarPedidosUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import com.manuelceron.pedidos.domain.model.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web layer only: the use cases are mocks, no Spring context, no security filters and no database. */
@ExtendWith(MockitoExtension.class)
class PedidoControllerTest {

    @Mock CrearPedidoUseCase crearPedido;
    @Mock CambiarEstadoPedidoUseCase cambiarEstado;
    @Mock ConsultarPedidosUseCase consultarPedidos;

    MockMvc mvc;

    /** What the security filter leaves after validating a token: here built by hand. */
    private static JwtAuthenticationToken token(Actor actor) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256")
                .subject(actor.id().toString()).claim("rol", actor.rol().name()).build();
        return new JwtAuthenticationToken(jwt);
    }

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PedidoController(crearPedido, cambiarEstado, consultarPedidos))
                .setControllerAdvice(new RestExceptionHandler())
                .build();
    }

    @Test
    void crearUsaElClienteDelTokenYDevuelve201ConLocation() throws Exception {
        Actor cliente = new Actor(UUID.randomUUID(), Rol.CLIENTE);
        Pedido pedido = Pedido.crear(cliente.id(), UUID.randomUUID(),
                List.of(new ItemPedido("Arepa de choclo", 2, new BigDecimal("9000"))), Instant.parse("2026-12-11T15:00:00Z"));
        when(crearPedido.crear(eq(cliente.id()), eq(pedido.restauranteId()), any())).thenReturn(pedido);

        mvc.perform(post("/pedidos").principal(token(cliente)).contentType(MediaType.APPLICATION_JSON).content("""
                        {"restauranteId":"%s",
                         "items":[{"productoId":"%s","cantidad":2}]}
                        """.formatted(pedido.restauranteId(), UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/pedidos/" + pedido.id()))
                .andExpect(jsonPath("$.estado").value("CREADO"))
                .andExpect(jsonPath("$.total").value(18000))
                .andExpect(jsonPath("$.items[0].plato").value("Arepa de choclo"));
    }

    @Test
    void entradaInvalidaDevuelve400ComoProblemDetail() throws Exception {
        mvc.perform(post("/pedidos").principal(token(new Actor(UUID.randomUUID(), Rol.CLIENTE)))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                        {"items":[{"cantidad":0}]}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errores[*].campo").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "restauranteId", "items[0].productoId", "items[0].cantidad")));
        verifyNoInteractions(crearPedido);
    }

    @Test
    void transicionInvalidaDevuelve409() throws Exception {
        UUID id = UUID.randomUUID();
        Actor restaurante = new Actor(UUID.randomUUID(), Rol.RESTAURANTE);
        when(cambiarEstado.cambiarEstado(id, EstadoPedido.ENTREGADO, restaurante))
                .thenThrow(new TransicionEstadoInvalidaException(EstadoPedido.CREADO, EstadoPedido.ENTREGADO));

        mvc.perform(patch("/pedidos/{id}/estado", id).principal(token(restaurante)).contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"ENTREGADO\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Un pedido CREADO no puede pasar a ENTREGADO"));
    }

    @Test
    void pedidoInexistenteDevuelve404() throws Exception {
        UUID id = UUID.randomUUID();
        Actor cliente = new Actor(UUID.randomUUID(), Rol.CLIENTE);
        when(consultarPedidos.buscarPorId(id, cliente)).thenThrow(new PedidoNoEncontradoException(id));

        mvc.perform(get("/pedidos/{id}", id).principal(token(cliente)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void listarDevuelveLosPedidosDelActorDelToken() throws Exception {
        Actor restaurante = new Actor(UUID.randomUUID(), Rol.RESTAURANTE);
        when(consultarPedidos.listar(restaurante)).thenReturn(List.of());

        mvc.perform(get("/pedidos").principal(token(restaurante))).andExpect(status().isOk());
        verify(consultarPedidos).listar(restaurante);
    }
}
