package com.manuelceron.pedidos.application.port.in;

import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.Producto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface GestionarCatalogoUseCase {

    /** The restaurant adds a dish to its own menu. */
    Producto crear(UUID restauranteId, String nombre, BigDecimal precio);

    Producto editar(UUID productoId, String nombre, BigDecimal precio, boolean disponible, Actor actor);

    List<Producto> catalogo(UUID restauranteId);
}
