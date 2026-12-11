package com.manuelceron.pedidos;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The whole app against a real PostgreSQL in Docker, with the same Flyway migrations as production.
 * Every subclass shares this exact configuration, so Spring reuses one context and one container for all of them.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=" + PruebaDeIntegracion.SECRETO_JWT,
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=WARN"})
@AutoConfigureMockMvc
@Import(PruebaDeIntegracion.Contenedores.class)
public abstract class PruebaDeIntegracion {

    /** Test-only key (32 bytes in base64); the real one comes from JWT_SECRET. */
    static final String SECRETO_JWT = "Y2xhdmUtZGUtcHJ1ZWJhcy1zb2xvLXBhcmEtdGVzdHMtMzI=";

    @TestConfiguration(proxyBeanMethods = false)
    static class Contenedores {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:18-alpine");
        }
    }
}
