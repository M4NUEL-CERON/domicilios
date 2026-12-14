package com.manuelceron.pedidos.application.service;

import com.manuelceron.pedidos.application.ProductoNoEncontradoException;
import com.manuelceron.pedidos.application.port.in.GestionarCatalogoUseCase;
import com.manuelceron.pedidos.application.port.out.CatalogoPort;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.Producto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class CatalogoService implements GestionarCatalogoUseCase {

    private final CatalogoPort catalogo;

    public CatalogoService(CatalogoPort catalogo) {
        this.catalogo = catalogo;
    }

    @Override
    @Transactional
    public Producto crear(UUID restauranteId, String nombre, BigDecimal precio) {
        return catalogo.guardar(Producto.nuevo(restauranteId, nombre, precio));
    }

    @Override
    @Transactional
    public Producto editar(UUID productoId, String nombre, BigDecimal precio, boolean disponible, Actor actor) {
        Producto actual = catalogo.buscarPorId(productoId).orElseThrow(() -> new ProductoNoEncontradoException(productoId));
        return catalogo.guardar(actual.editar(nombre, precio, disponible, actor));
    }

    @Override
    public List<Producto> catalogo(UUID restauranteId) {
        return catalogo.productosDe(restauranteId);
    }
}
