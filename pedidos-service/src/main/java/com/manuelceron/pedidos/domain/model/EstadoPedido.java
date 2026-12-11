package com.manuelceron.pedidos.domain.model;

public enum EstadoPedido {
    CREADO, CONFIRMADO, EN_CAMINO, ENTREGADO, CANCELADO;

    /** The state machine of an order: the only place that decides which move is legal. */
    public boolean puedePasarA(EstadoPedido destino) {
        return switch (this) {
            case CREADO -> destino == CONFIRMADO || destino == CANCELADO;
            case CONFIRMADO -> destino == EN_CAMINO || destino == CANCELADO;
            case EN_CAMINO -> destino == ENTREGADO;
            case ENTREGADO, CANCELADO -> false;
        };
    }

    /** Who may move an order INTO this state: the restaurant runs the order, either side can cancel it. */
    public boolean loPuedeDecidir(Rol rol) {
        return switch (this) {
            case CREADO -> false;
            case CONFIRMADO, EN_CAMINO, ENTREGADO -> rol == Rol.RESTAURANTE;
            case CANCELADO -> true;
        };
    }
}
