package com.manuelceron.pedidos.infrastructure.adapter.in.rest;

import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.Rol;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

final class ActorDelToken {

    private ActorDelToken() {
    }

    /** The token was signed by us at login: "sub" is the user id, "rol" its role. */
    static Actor de(JwtAuthenticationToken auth) {
        return new Actor(UUID.fromString(auth.getName()), Rol.valueOf(auth.getToken().getClaimAsString("rol")));
    }
}
