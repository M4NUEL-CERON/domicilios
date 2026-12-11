package com.manuelceron.pedidos.infrastructure.security;

import com.manuelceron.pedidos.domain.model.Rol;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "usuarios")
class UsuarioJpaEntity {

    @Id
    @GeneratedValue
    UUID id;
    String email;
    String passwordHash;
    @Enumerated(EnumType.STRING)
    Rol rol;
    Instant creadoEn;

    protected UsuarioJpaEntity() {
    }

    UsuarioJpaEntity(String email, String passwordHash, Rol rol, Instant creadoEn) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.creadoEn = creadoEn;
    }
}
