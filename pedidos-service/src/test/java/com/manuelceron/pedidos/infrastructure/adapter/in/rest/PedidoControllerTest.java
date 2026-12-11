package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.application.PedidoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.ConsultarPedidosUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Web layer only: the use cases are mocks, no Spring context and no database. */
@ExtendWith(MockitoExtension.class)
class PedidoControllerTest {

    @Mock CrearPedidoUseCase crearPedido;
    @Mock CambiarEstadoPedidoUseCase cambiarEstado;
    @Mock ConsultarPedidosUseCase consultarPedidos;

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new PedidoController(crearPedido, cambiarEstado, consultarPedidos))
                .setControllerAdvice(new RestExceptionHandler())
                .build();
    }

    @Test
    void crearDevuelve201ConLocationYElPedido() throws Exception {
        Pedido pedido = Pedido.crear(UUID.randomUUID(), UUID.randomUUID(),
                List.of(new ItemPedido("Arepa de choclo", 2, new BigDecimal("9000"))), Instant.parse("2026-12-11T15:00:00Z"));
        when(crearPedido.crear(any(), any(), any())).thenReturn(pedido);

        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"clienteId":"%s","restauranteId":"%s",
                         "items":[{"plato":"Arepa de choclo","cantidad":2,"precioUnitario":9000}]}
                        """.formatted(pedido.clienteId(), pedido.restauranteId())))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/pedidos/" + pedido.id()))
                .andExpect(jsonPath("$.estado").value("CREADO"))
                .andExpect(jsonPath("$.total").value(18000));
    }

    @Test
    void entradaInvalidaDevuelve400ComoProblemDetail() throws Exception {
        mvc.perform(post("/pedidos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"clienteId":"%s","items":[{"plato":"","cantidad":0,"precioUnitario":-5}]}
                        """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errores[*].campo").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "restauranteId", "items[0].plato", "items[0].cantidad", "items[0].precioUnitario")));
        verifyNoInteractions(crearPedido);
    }

    @Test
    void transicionInvalidaDevuelve409() throws Exception {
        UUID id = UUID.randomUUID();
        when(cambiarEstado.cambiarEstado(id, EstadoPedido.ENTREGADO))
                .thenThrow(new TransicionEstadoInvalidaException(EstadoPedido.CREADO, EstadoPedido.ENTREGADO));

        mvc.perform(patch("/pedidos/{id}/estado", id).contentType(MediaType.APPLICATION_JSON).content("{\"estado\":\"ENTREGADO\"}"))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Un pedido CREADO no puede pasar a ENTREGADO"));
    }

    @Test
    void pedidoInexistenteDevuelve404() throws Exception {
        UUID id = UUID.randomUUID();
        when(consultarPedidos.buscarPorId(id)).thenThrow(new PedidoNoEncontradoException(id));

        mvc.perform(get("/pedidos/{id}", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
