package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.ItemPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** JSON contract of the API, separate from the domain so the API can change without touching it. */
final class PedidoDtos {

    private PedidoDtos() {
    }

    // shortcut: clienteId and prices come from the client; the JWT user (week 2) and the dish catalog (week 4) replace them
    record CrearPedidoRequest(@NotNull UUID clienteId,
                              @NotNull UUID restauranteId,
                              @NotEmpty List<@Valid @NotNull ItemDto> items) {
    }

    // limits match the columns (VARCHAR(120), NUMERIC(12,2)) so bad input is a 400, never a database error
    record ItemDto(@NotBlank @Size(max = 120) String plato,
                   @Min(1) int cantidad,
                   @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal precioUnitario) {

        ItemPedido aDominio() {
            return new ItemPedido(plato, cantidad, precioUnitario);
        }
    }

    record CambiarEstadoRequest(@NotNull EstadoPedido estado) {
    }

    record PedidoResponse(UUID id, UUID clienteId, UUID restauranteId, EstadoPedido estado,
                          List<ItemDto> items, BigDecimal total, Instant creadoEn) {

        static PedidoResponse desde(Pedido p) {
            List<ItemDto> items = p.items().stream()
                    .map(i -> new ItemDto(i.plato(), i.cantidad(), i.precioUnitario()))
                    .toList();
            return new PedidoResponse(p.id(), p.clienteId(), p.restauranteId(), p.estado(), items, p.total(), p.creadoEn());
        }
    }
}
