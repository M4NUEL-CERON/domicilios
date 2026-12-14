package com.manuelceron.pedidos;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

/**
 * The whole app against a real PostgreSQL, Kafka and Redis in Docker, with the same Flyway migrations as production.
 * Every subclass shares this exact configuration, so Spring reuses one context and one container for all of them.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=" + PruebaDeIntegracion.SECRETO_JWT,
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN",
        // the relay never fires by itself in tests (it would add queries to the N+1 count); tests call it directly
        "app.outbox.intervalo=PT1H"})
@AutoConfigureMockMvc
@Import(PruebaDeIntegracion.Contenedores.class)
public abstract class PruebaDeIntegracion {

    /** Test-only key (32 bytes in base64); the real one comes from JWT_SECRET. */
    static final String SECRETO_JWT = "Y2xhdmUtZGUtcHJ1ZWJhcy1zb2xvLXBhcmEtdGVzdHMtMzI=";

    @Autowired
    protected JdbcTemplate jdbc;

    /** A restaurant row without going through HTTP, for tests that start at the use cases. */
    protected UUID nuevoRestaurante() {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO usuarios (id, email, password_hash, rol, creado_en) VALUES (?, ?, 'x', 'RESTAURANTE', now())",
                id, "restaurante-" + id + "@ejemplo.com");
        return id;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Contenedores {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:18-alpine");
        }

        @Bean
        @ServiceConnection
        KafkaContainer kafka() {
            return new KafkaContainer("apache/kafka-native:4.0.0");
        }

        @Bean
        @ServiceConnection(name = "redis")
        GenericContainer<?> redis() {
            return new GenericContainer<>("redis:8-alpine").withExposedPorts(6379);
        }
    }
}
