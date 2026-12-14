package com.manuelceron.pedidos.application.port.out;

import com.manuelceron.pedidos.domain.model.Producto;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The menus. How they are stored and cached is the adapter's business. */
public interface CatalogoPort {

    /** The whole menu of a restaurant, sorted by name. Read on every order, so it may come from a cache. */
    List<Producto> productosDe(UUID restauranteId);

    /** Always from the database: used before an edit. */
    Optional<Producto> buscarPorId(UUID productoId);

    /** Creates or updates; a cached copy of the menu must not outlive this change. */
    Producto guardar(Producto producto);
}
