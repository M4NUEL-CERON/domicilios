package com.manuelceron.pedidos.infrastructure.adapter.out.catalogo;

import com.manuelceron.pedidos.domain.model.Producto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

/** The one case the integration test cannot show without stopping the shared Redis: Redis is down. */
@ExtendWith(MockitoExtension.class)
class CatalogoAdapterTest {

    @Mock
    ProductoJpaRepository jpa;
    @Mock
    StringRedisTemplate redis;
    @Mock
    ValueOperations<String, String> valores;

    @Test
    void siRedisNoRespondeElMenuSaleDeLaBaseDeDatos() {
        UUID restaurante = UUID.randomUUID();
        ProductoJpaEntity ajiaco = new ProductoJpaEntity(UUID.randomUUID(), restaurante);
        ajiaco.nombre = "Ajiaco";
        ajiaco.precio = new BigDecimal("28000");
        ajiaco.disponible = true;
        when(jpa.findByRestauranteIdOrderByNombre(restaurante)).thenReturn(List.of(ajiaco));
        when(redis.opsForValue()).thenReturn(valores);
        when(valores.get(anyString())).thenThrow(new RedisConnectionFailureException("Redis caído"));
        doThrow(new RedisConnectionFailureException("Redis caído")).when(valores).set(anyString(), anyString(), any(Duration.class));

        CatalogoAdapter adapter = new CatalogoAdapter(jpa, redis, JsonMapper.builder().build(), Duration.ofMinutes(10), true);

        assertThat(adapter.productosDe(restaurante)).extracting(Producto::nombre).containsExactly("Ajiaco");
    }
}
