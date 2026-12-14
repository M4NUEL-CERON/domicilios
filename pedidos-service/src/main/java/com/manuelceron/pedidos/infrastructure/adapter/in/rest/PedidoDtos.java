package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** JSON contract of the API, separate from the domain so the API can change without touching it. */
final class PedidoDtos {

    private PedidoDtos() {
    }

    // no clienteId: the client is whoever the token says. No price either: it comes from the menu
    record CrearPedidoRequest(@NotNull UUID restauranteId,
                              @NotEmpty List<@Valid @NotNull LineaDto> items) {
    }

    record LineaDto(@NotNull UUID productoId, @Min(1) int cantidad) {

        CrearPedidoUseCase.Linea aCasoDeUso() {
            return new CrearPedidoUseCase.Linea(productoId, cantidad);
        }
    }

    record ItemResponse(String plato, int cantidad, BigDecimal precioUnitario) {
    }

    record CambiarEstadoRequest(@NotNull EstadoPedido estado) {
    }

    record PedidoResponse(UUID id, UUID clienteId, UUID restauranteId, EstadoPedido estado,
                          List<ItemResponse> items, BigDecimal total, Instant creadoEn) {

        static PedidoResponse desde(Pedido p) {
            List<ItemResponse> items = p.items().stream()
                    .map(i -> new ItemResponse(i.plato(), i.cantidad(), i.precioUnitario()))
                    .toList();
            return new PedidoResponse(p.id(), p.clienteId(), p.restauranteId(), p.estado(), items, p.total(), p.creadoEn());
        }
    }
}
