package com.manuelceron.pedidos.domain.model;

import com.manuelceron.pedidos.domain.exception.AccionNoPermitidaException;
import com.manuelceron.pedidos.domain.exception.ProductoNoDisponibleException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductoTest {

    private final UUID restaurante = UUID.randomUUID();
    private final Producto ajiaco = Producto.nuevo(restaurante, "Ajiaco", new BigDecimal("28000"));

    @Test
    void unProductoNuevoEstaDisponibleYNoPuedeSerGratisNiSinNombre() {
        assertThat(ajiaco.disponible()).isTrue();
        assertThatThrownBy(() -> Producto.nuevo(restaurante, "Ajiaco", BigDecimal.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Producto.nuevo(restaurante, " ", BigDecimal.TEN)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloSuRestauranteLoEdita() {
        Producto editado = ajiaco.editar("Ajiaco santafereño", new BigDecimal("30000"), false, new Actor(restaurante, Rol.RESTAURANTE));
        assertThat(editado.id()).isEqualTo(ajiaco.id());
        assertThat(editado.disponible()).isFalse();

        assertThatThrownBy(() -> ajiaco.editar("x", BigDecimal.ONE, true, new Actor(UUID.randomUUID(), Rol.RESTAURANTE)))
                .isInstanceOf(AccionNoPermitidaException.class);
        // a client whose id happened to equal the restaurant's still is not a restaurant
        assertThatThrownBy(() -> ajiaco.editar("x", BigDecimal.ONE, true, new Actor(restaurante, Rol.CLIENTE)))
                .isInstanceOf(AccionNoPermitidaException.class);
    }

    @Test
    void elPedidoCopiaNombreYPrecioYNoAceptaProductosAgotados() {
        assertThat(ajiaco.paraPedido(2)).isEqualTo(new ItemPedido("Ajiaco", 2, new BigDecimal("28000")));

        Producto agotado = ajiaco.editar("Ajiaco", new BigDecimal("28000"), false, new Actor(restaurante, Rol.RESTAURANTE));
        assertThatThrownBy(() -> agotado.paraPedido(1)).isInstanceOf(ProductoNoDisponibleException.class);
    }
}
