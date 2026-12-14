package com.manuelceron.pedidos.infrastructure.adapter.out.catalogo;

import com.manuelceron.pedidos.application.port.out.CatalogoPort;
import com.manuelceron.pedidos.domain.model.Producto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Menus in PostgreSQL, with a cache-aside copy in Redis: read the cache, on a miss read the database and fill it.
 * Redis is only a speed-up: if it fails, the menu is read from the database and the order still goes through.
 */
@Component
class CatalogoAdapter implements CatalogoPort {

    private static final Logger log = LoggerFactory.getLogger(CatalogoAdapter.class);
    private static final TypeReference<List<Producto>> LISTA = new TypeReference<>() {
    };

    private final ProductoJpaRepository jpa;
    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final Duration ttl;
    private final boolean conCache;

    CatalogoAdapter(ProductoJpaRepository jpa, StringRedisTemplate redis, JsonMapper json,
                    @Value("${app.catalogo.ttl}") Duration ttl, @Value("${app.catalogo.cache:true}") boolean conCache) {
        this.jpa = jpa;
        this.redis = redis;
        this.json = json;
        this.ttl = ttl;
        this.conCache = conCache;
    }

    // "v1": if the cached JSON ever changes shape, a new prefix makes old entries simply unused until they expire
    static String clave(UUID restauranteId) {
        return "catalogo:v1:" + restauranteId;
    }

    @Override
    public List<Producto> productosDe(UUID restauranteId) {
        if (!conCache) return desdeLaBaseDeDatos(restauranteId);
        String clave = clave(restauranteId);
        try {
            String cacheado = redis.opsForValue().get(clave);
            if (cacheado != null) return json.readValue(cacheado, LISTA);
        } catch (DataAccessException | JacksonException e) {
            log.warn("Caché de catálogo no disponible al leer {}; se usa la base de datos", clave, e);
        }
        List<Producto> productos = desdeLaBaseDeDatos(restauranteId);
        try {
            // the TTL bounds how long a stale copy can live if an invalidation is ever lost
            redis.opsForValue().set(clave, json.writeValueAsString(productos), ttl);
        } catch (DataAccessException e) {
            log.warn("No se pudo guardar {} en la caché", clave, e);
        }
        return productos;
    }

    private List<Producto> desdeLaBaseDeDatos(UUID restauranteId) {
        return jpa.findByRestauranteIdOrderByNombre(restauranteId).stream().map(CatalogoAdapter::aDominio).toList();
    }

    @Override
    public Optional<Producto> buscarPorId(UUID productoId) {
        return jpa.findById(productoId).map(CatalogoAdapter::aDominio);
    }

    @Override
    public Producto guardar(Producto producto) {
        ProductoJpaEntity entity = jpa.findById(producto.id())
                .orElseGet(() -> new ProductoJpaEntity(producto.id(), producto.restauranteId()));
        entity.nombre = producto.nombre();
        entity.precio = producto.precio();
        entity.disponible = producto.disponible();
        Producto guardado = aDominio(jpa.save(entity));
        if (conCache) invalidarAlConfirmar(producto.restauranteId());
        return guardado;
    }

    /**
     * Deletes the cached menu only after the commit. Deleting before would let a request that reads in between
     * put the old menu back in the cache. Requires the caller's transaction (the services open one).
     */
    private void invalidarAlConfirmar(UUID restauranteId) {
        String clave = clave(restauranteId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    redis.delete(clave);
                } catch (DataAccessException e) {
                    log.warn("No se pudo invalidar {}; quedará vieja hasta que venza el TTL", clave, e);
                }
            }
        });
    }

    private static Producto aDominio(ProductoJpaEntity e) {
        return new Producto(e.id, e.restauranteId, e.nombre, e.precio, e.disponible);
    }
}
