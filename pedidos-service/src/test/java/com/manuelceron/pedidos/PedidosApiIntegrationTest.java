package com.manuelceron.pedidos;

import com.jayway.jsonpath.JsonPath;
import com.manuelceron.pedidos.domain.model.Rol;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP in, PostgreSQL out, with the real security filter chain and real JWTs. */
class PedidosApiIntegrationTest extends PruebaDeIntegracion {

    @Autowired
    MockMvc mvc;

    private record Usuario(UUID id, String bearer) {
    }

    private ResultActions enviar(MockHttpServletRequestBuilder req, String json) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private Usuario nuevoUsuario(Rol rol) throws Exception {
        String email = rol.name().toLowerCase() + "-" + UUID.randomUUID() + "@ejemplo.com";
        String registro = enviar(post("/auth/registro"), """
                {"email":"%s","password":"clave-segura-1","rol":"%s"}""".formatted(email, rol))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String login = enviar(post("/auth/login"), """
                {"email":"%s","password":"clave-segura-1"}""".formatted(email))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return new Usuario(UUID.fromString(JsonPath.read(registro, "$.id")), "Bearer " + JsonPath.read(login, "$.token"));
    }

    private ResultActions cambiarEstado(Usuario quien, String pedidoId, String estado) throws Exception {
        return enviar(patch("/pedidos/{id}/estado", pedidoId).header(HttpHeaders.AUTHORIZATION, quien.bearer()),
                "{\"estado\":\"" + estado + "\"}");
    }

    @Test
    void registroLoginYErroresDeCredenciales() throws Exception {
        String email = "ana-" + UUID.randomUUID() + "@ejemplo.com";
        enviar(post("/auth/registro"), """
                {"email":"%s","password":"clave-segura-1","rol":"CLIENTE"}""".formatted(email))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));

        // the same email in capitals is the same account
        enviar(post("/auth/registro"), """
                {"email":"%s","password":"otra-clave-22","rol":"CLIENTE"}""".formatted(email.toUpperCase()))
                .andExpect(status().isConflict());

        enviar(post("/auth/login"), """
                {"email":"%s","password":"no-es-esta-clave"}""".formatted(email))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        enviar(post("/auth/login"), """
                {"email":"%s","password":"clave-segura-1"}""".formatted(email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void sinTokenOConUnTokenFalsoLaRespuestaEs401() throws Exception {
        mvc.perform(get("/pedidos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, containsString("Bearer")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(get("/pedidos").header(HttpHeaders.AUTHORIZATION, "Bearer eyJhbGciOiJIUzI1NiJ9.e30.firma-falsa"))
                .andExpect(status().isUnauthorized());
    }

    /** POST /productos as that restaurant; returns the new dish id. */
    private String nuevoProducto(Usuario restaurante, String nombre, int precio) throws Exception {
        String creado = enviar(post("/productos").header(HttpHeaders.AUTHORIZATION, restaurante.bearer()), """
                {"nombre":"%s","precio":%d}""".formatted(nombre, precio))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(creado, "$.id");
    }

    private static String pedidoDe(Usuario restaurante, String productoId, int cantidad) {
        return """
                {"restauranteId":"%s","items":[{"productoId":"%s","cantidad":%d}]}"""
                .formatted(restaurante.id(), productoId, cantidad);
    }

    @Test
    void elPrecioSaleDelMenuYCadaRestauranteSoloEditaElSuyo() throws Exception {
        Usuario cliente = nuevoUsuario(Rol.CLIENTE);
        Usuario restaurante = nuevoUsuario(Rol.RESTAURANTE);
        Usuario otroRestaurante = nuevoUsuario(Rol.RESTAURANTE);
        String bandeja = nuevoProducto(restaurante, "Bandeja paisa", 35000);
        String otroPlato = nuevoProducto(otroRestaurante, "Lechona", 20000);

        // a price sent by the client is ignored: the menu decides
        String conPrecioFalso = """
                {"restauranteId":"%s","items":[{"productoId":"%s","cantidad":1,"precioUnitario":1}]}"""
                .formatted(restaurante.id(), bandeja);
        String primero = enviar(post("/pedidos").header(HttpHeaders.AUTHORIZATION, cliente.bearer()), conPrecioFalso)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].plato").value("Bandeja paisa"))
                .andExpect(jsonPath("$.total").value(35000.0))
                .andReturn().getResponse().getContentAsString();

        // a dish of another restaurant, or an unknown id, is not on this menu
        enviar(post("/pedidos").header(HttpHeaders.AUTHORIZATION, cliente.bearer()), pedidoDe(restaurante, otroPlato, 1))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        String edicion = """
                {"nombre":"Bandeja paisa","precio":38000,"disponible":true}""";
        enviar(put("/productos/{id}", bandeja).header(HttpHeaders.AUTHORIZATION, otroRestaurante.bearer()), edicion)
                .andExpect(status().isForbidden());
        enviar(put("/productos/{id}", bandeja).header(HttpHeaders.AUTHORIZATION, cliente.bearer()), edicion)
                .andExpect(status().isForbidden());
        enviar(put("/productos/{id}", bandeja).header(HttpHeaders.AUTHORIZATION, restaurante.bearer()), edicion)
                .andExpect(status().isOk());

        // the new price reaches the next order at once (the cached menu was invalidated); the old order keeps its price
        mvc.perform(get("/restaurantes/{id}/productos", restaurante.id()).header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
                .andExpect(jsonPath("$[0].precio").value(38000.0));
        enviar(post("/pedidos").header(HttpHeaders.AUTHORIZATION, cliente.bearer()), pedidoDe(restaurante, bandeja, 1))
                .andExpect(jsonPath("$.total").value(38000.0));
        mvc.perform(get("/pedidos/{id}", (String) JsonPath.read(primero, "$.id")).header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
                .andExpect(jsonPath("$.total").value(35000.0));

        // sold out: it can no longer be ordered
        enviar(put("/productos/{id}", bandeja).header(HttpHeaders.AUTHORIZATION, restaurante.bearer()), """
                {"nombre":"Bandeja paisa","precio":38000,"disponible":false}""").andExpect(status().isOk());
        enviar(post("/pedidos").header(HttpHeaders.AUTHORIZATION, cliente.bearer()), pedidoDe(restaurante, bandeja, 1))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void unPedidoDeInicioAFinConCadaRolEnSuLugar() throws Exception {
        Usuario cliente = nuevoUsuario(Rol.CLIENTE);
        Usuario restaurante = nuevoUsuario(Rol.RESTAURANTE);
        Usuario otroCliente = nuevoUsuario(Rol.CLIENTE);
        String pedido = pedidoDe(restaurante, nuevoProducto(restaurante, "Ajiaco", 28000), 2);

        // only clients order (rule by URL in SecurityConfig)
        enviar(post("/pedidos").header(HttpHeaders.AUTHORIZATION, restaurante.bearer()), pedido)
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        String creado = enviar(post("/pedidos").header(HttpHeaders.AUTHORIZATION, cliente.bearer()), pedido)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").value(cliente.id().toString()))
                .andExpect(jsonPath("$.total").value(56000.0))
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(creado, "$.id");

        // rules in the domain: the client cannot confirm, a stranger cannot even see it
        cambiarEstado(cliente, id, "CONFIRMADO").andExpect(status().isForbidden());
        mvc.perform(get("/pedidos/{id}", id).header(HttpHeaders.AUTHORIZATION, otroCliente.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/pedidos").header(HttpHeaders.AUTHORIZATION, otroCliente.bearer()))
                .andExpect(jsonPath("$[*].id", not(hasItem(id))));

        mvc.perform(get("/pedidos").header(HttpHeaders.AUTHORIZATION, restaurante.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(id)));
        cambiarEstado(restaurante, id, "CONFIRMADO").andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("CONFIRMADO"));
        cambiarEstado(restaurante, id, "ENTREGADO").andExpect(status().isConflict());
        cambiarEstado(cliente, id, "CANCELADO").andExpect(status().isOk());

        mvc.perform(get("/pedidos/{id}", id).header(HttpHeaders.AUTHORIZATION, cliente.bearer()))
                .andExpect(jsonPath("$.estado").value("CANCELADO"));
    }
}
