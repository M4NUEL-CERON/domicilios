package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.application.port.in.GestionarCatalogoUseCase;
import com.manuelceron.pedidos.domain.model.Producto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Menus: anyone logged in reads them; a restaurant writes only its own (URL rule + domain check). */
@RestController
class CatalogoController {

    // limits match the columns (VARCHAR(120), NUMERIC(12,2)) so bad input is a 400, never a database error
    record CrearProductoRequest(@NotBlank @Size(max = 120) String nombre,
                                @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal precio) {
    }

    record EditarProductoRequest(@NotBlank @Size(max = 120) String nombre,
                                 @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal precio,
                                 @NotNull Boolean disponible) {
    }

    // own response type, as in PedidoDtos: the JSON contract does not follow every change in the domain
    record ProductoResponse(UUID id, UUID restauranteId, String nombre, BigDecimal precio, boolean disponible) {

        static ProductoResponse desde(Producto p) {
            return new ProductoResponse(p.id(), p.restauranteId(), p.nombre(), p.precio(), p.disponible());
        }
    }

    private final GestionarCatalogoUseCase catalogo;

    CatalogoController(GestionarCatalogoUseCase catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/restaurantes/{restauranteId}/productos")
    List<ProductoResponse> menu(@PathVariable UUID restauranteId) {
        return catalogo.catalogo(restauranteId).stream().map(ProductoResponse::desde).toList();
    }

    @PostMapping("/productos")
    ResponseEntity<ProductoResponse> crear(@Valid @RequestBody CrearProductoRequest req, JwtAuthenticationToken auth) {
        Producto producto = catalogo.crear(ActorDelToken.de(auth).id(), req.nombre(), req.precio());
        return ResponseEntity.created(URI.create("/productos/" + producto.id())).body(ProductoResponse.desde(producto));
    }

    @PutMapping("/productos/{id}")
    ProductoResponse editar(@PathVariable UUID id, @Valid @RequestBody EditarProductoRequest req, JwtAuthenticationToken auth) {
        return ProductoResponse.desde(catalogo.editar(id, req.nombre(), req.precio(), req.disponible(), ActorDelToken.de(auth)));
    }
}
