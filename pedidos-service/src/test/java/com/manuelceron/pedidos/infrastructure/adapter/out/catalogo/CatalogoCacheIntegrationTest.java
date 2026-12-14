package com.manuelceron.pedidos.infrastructure.adapter.out.catalogo;

import com.manuelceron.pedidos.PruebaDeIntegracion;
import com.manuelceron.pedidos.application.port.in.GestionarCatalogoUseCase;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.Producto;
import com.manuelceron.pedidos.domain.model.Rol;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** Cache-aside against a real Redis: filled on a miss, with a TTL, served on a hit, deleted by an edit. */
class CatalogoCacheIntegrationTest extends PruebaDeIntegracion {

    @Autowired
    GestionarCatalogoUseCase catalogo;
    @Autowired
    StringRedisTemplate redis;

    @Test
    void elMenuSeSirveDesdeRedisHastaQueUnaEdicionLoInvalida() {
        UUID restaurante = nuevoRestaurante();
        Producto ajiaco = catalogo.crear(restaurante, "Ajiaco", new BigDecimal("28000"));
        String clave = CatalogoAdapter.clave(restaurante);
        assertThat(redis.hasKey(clave)).isFalse();

        // miss: read from PostgreSQL and stored in Redis with its TTL
        assertThat(catalogo.catalogo(restaurante)).extracting(p -> p.precio().intValue()).containsExactly(28000);
        assertThat(redis.getExpire(clave)).isBetween(1L, 600L);

        // change the row behind the application's back: a hit does not even look at the database
        jdbc.update("UPDATE productos SET precio = 1 WHERE id = ?", ajiaco.id());
        assertThat(catalogo.catalogo(restaurante)).extracting(p -> p.precio().intValue()).containsExactly(28000);

        // an edit through the application deletes the cached menu after its commit
        catalogo.editar(ajiaco.id(), "Ajiaco santafereño", new BigDecimal("30000"), true, new Actor(restaurante, Rol.RESTAURANTE));
        assertThat(redis.hasKey(clave)).isFalse();
        assertThat(catalogo.catalogo(restaurante)).extracting(Producto::nombre, p -> p.precio().intValue())
                .containsExactly(tuple("Ajiaco santafereño", 30000));
    }
}
