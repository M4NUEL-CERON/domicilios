package com.manuelceron.pedidos.domain.model;

import java.util.Objects;
import java.util.UUID;

/** Who is acting: a client, or a restaurant (a RESTAURANTE user's id is the restaurant's id). */
public record Actor(UUID id, Rol rol) {

    public Actor {
        Objects.requireNonNull(id);
        Objects.requireNonNull(rol);
    }
}
