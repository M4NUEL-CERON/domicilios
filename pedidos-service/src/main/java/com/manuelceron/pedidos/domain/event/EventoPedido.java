package com.manuelceron.pedidos.domain.event;

import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.Pedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Something that happened to an order, as other services see it.
 * eventoId is unique per event: consumers use it to ignore a repeated delivery.
 */
public record EventoPedido(UUID eventoId, String tipo, UUID pedidoId, UUID clienteId, UUID restauranteId,
                           EstadoPedido estado, BigDecimal total, Instant ocurridoEn) {

    public static final String PEDIDO_CREADO = "PedidoCreado";
    public static final String ESTADO_CAMBIADO = "EstadoPedidoCambiado";

    public static EventoPedido creado(Pedido pedido, Instant ahora) {
        return de(PEDIDO_CREADO, pedido, ahora);
    }

    public static EventoPedido estadoCambiado(Pedido pedido, Instant ahora) {
        return de(ESTADO_CAMBIADO, pedido, ahora);
    }

    private static EventoPedido de(String tipo, Pedido p, Instant ahora) {
        return new EventoPedido(UUID.randomUUID(), tipo, p.id(), p.clienteId(), p.restauranteId(), p.estado(), p.total(), ahora);
    }
}
