package com.manuelceron.pedidos.domain.model;

import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PedidoTest {

    private static final Instant AHORA = Instant.parse("2026-12-11T15:00:00Z");

    private static Pedido pedidoEn(EstadoPedido estado) {
        return Pedido.reconstruir(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                List.of(new ItemPedido("Bandeja paisa", 1, new BigDecimal("32000"))), estado, AHORA);
    }

    @Test
    void unPedidoNuevoEmpiezaCreadoYSumaSusItems() {
        Pedido pedido = Pedido.crear(UUID.randomUUID(), UUID.randomUUID(), List.of(
                new ItemPedido("Bandeja paisa", 2, new BigDecimal("32000")),
                new ItemPedido("Limonada", 1, new BigDecimal("6500.50"))), AHORA);

        assertThat(pedido.estado()).isEqualTo(EstadoPedido.CREADO);
        assertThat(pedido.id()).isNotNull();
        assertThat(pedido.total()).isEqualByComparingTo("70500.50");
    }

    @Test
    void unPedidoSinItemsNoSePuedeCrear() {
        assertThatThrownBy(() -> Pedido.crear(UUID.randomUUID(), UUID.randomUUID(), List.of(), AHORA))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unItemNecesitaCantidadPositivaYPrecioNoNegativo() {
        assertThatThrownBy(() -> new ItemPedido("Arepa", 0, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ItemPedido("Arepa", 1, new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ItemPedido(" ", 1, BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({
            "CREADO, CONFIRMADO", "CREADO, CANCELADO",
            "CONFIRMADO, EN_CAMINO", "CONFIRMADO, CANCELADO",
            "EN_CAMINO, ENTREGADO"})
    void transicionesPermitidas(EstadoPedido desde, EstadoPedido hacia) {
        Pedido pedido = pedidoEn(desde);
        pedido.cambiarEstado(hacia);
        assertThat(pedido.estado()).isEqualTo(hacia);
    }

    @ParameterizedTest
    @CsvSource({
            "CREADO, EN_CAMINO", "CREADO, ENTREGADO", "CREADO, CREADO",
            "CONFIRMADO, ENTREGADO",
            "EN_CAMINO, CANCELADO",
            "ENTREGADO, CANCELADO", "CANCELADO, CONFIRMADO"})
    void transicionesProhibidasLanzanErrorYNoCambianElEstado(EstadoPedido desde, EstadoPedido hacia) {
        Pedido pedido = pedidoEn(desde);
        assertThatThrownBy(() -> pedido.cambiarEstado(hacia)).isInstanceOf(TransicionEstadoInvalidaException.class);
        assertThat(pedido.estado()).isEqualTo(desde);
    }

    @Test
    void losItemsNoSePuedenModificarDesdeAfuera() {
        Pedido pedido = pedidoEn(EstadoPedido.CREADO);
        assertThatThrownBy(() -> pedido.items().clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
