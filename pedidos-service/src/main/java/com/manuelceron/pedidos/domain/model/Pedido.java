package com.manuelceron.pedidos.domain.model;

import com.manuelceron.pedidos.domain.exception.AccionNoPermitidaException;
import com.manuelceron.pedidos.domain.exception.TransicionEstadoInvalidaException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Aggregate root: the only way to change an order's state is through this class. */
public class Pedido {

    private final UUID id;
    private final UUID clienteId;
    private final UUID restauranteId;
    private final List<ItemPedido> items;
    private final Instant creadoEn;
    private EstadoPedido estado;

    private Pedido(UUID id, UUID clienteId, UUID restauranteId, List<ItemPedido> items,
                   EstadoPedido estado, Instant creadoEn) {
        this.id = Objects.requireNonNull(id);
        this.clienteId = Objects.requireNonNull(clienteId, "El cliente es obligatorio");
        this.restauranteId = Objects.requireNonNull(restauranteId, "El restaurante es obligatorio");
        if (items == null || items.isEmpty()) throw new IllegalArgumentException("Un pedido necesita al menos un ítem");
        this.items = List.copyOf(items);
        this.estado = Objects.requireNonNull(estado);
        this.creadoEn = Objects.requireNonNull(creadoEn);
    }

    /** A new order always starts as CREADO; the id is made here so it exists before the database sees it. */
    public static Pedido crear(UUID clienteId, UUID restauranteId, List<ItemPedido> items, Instant ahora) {
        return new Pedido(UUID.randomUUID(), clienteId, restauranteId, items, EstadoPedido.CREADO, ahora);
    }

    /** Rebuilds an order already saved; used only by the persistence adapter. */
    public static Pedido reconstruir(UUID id, UUID clienteId, UUID restauranteId, List<ItemPedido> items,
                                     EstadoPedido estado, Instant creadoEn) {
        return new Pedido(id, clienteId, restauranteId, items, estado, creadoEn);
    }

    /** True if the actor is this order's client or its restaurant. */
    public boolean participa(Actor actor) {
        return switch (actor.rol()) {
            case CLIENTE -> clienteId.equals(actor.id());
            case RESTAURANTE -> restauranteId.equals(actor.id());
        };
    }

    /** First who may do it (403), then whether the state machine allows it (409). */
    public void cambiarEstado(EstadoPedido destino, Actor actor) {
        if (!participa(actor) || !destino.loPuedeDecidir(actor.rol())) throw new AccionNoPermitidaException(actor.rol(), destino);
        if (!estado.puedePasarA(destino)) throw new TransicionEstadoInvalidaException(estado, destino);
        estado = destino;
    }

    public BigDecimal total() {
        return items.stream().map(ItemPedido::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public UUID id() { return id; }
    public UUID clienteId() { return clienteId; }
    public UUID restauranteId() { return restauranteId; }
    public List<ItemPedido> items() { return items; }
    public EstadoPedido estado() { return estado; }
    public Instant creadoEn() { return creadoEn; }
}
