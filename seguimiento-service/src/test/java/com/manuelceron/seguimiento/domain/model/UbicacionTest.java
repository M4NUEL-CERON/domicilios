package com.manuelceron.seguimiento.domain.model;

import com.manuelceron.seguimiento.domain.exception.CoordenadasInvalidasException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UbicacionTest {

    @Test
    void aceptaLosBordesDelMapa() {
        assertThat(new Ubicacion(UUID.randomUUID(), -90, 180, Instant.EPOCH).latitud()).isEqualTo(-90);
    }

    @Test
    void rechazaCoordenadasFueraDeRango() {
        assertThatThrownBy(() -> new Ubicacion(UUID.randomUUID(), 90.1, 0, Instant.EPOCH))
                .isInstanceOf(CoordenadasInvalidasException.class);
        assertThatThrownBy(() -> new Ubicacion(UUID.randomUUID(), 0, -180.5, Instant.EPOCH))
                .isInstanceOf(CoordenadasInvalidasException.class);
    }

    @Test
    void soloUnPedidoEnCaminoAdmiteUbicaciones() {
        assertThat(new PedidoConsultado(UUID.randomUUID(), "EN_CAMINO").admiteUbicaciones()).isTrue();
        assertThat(new PedidoConsultado(UUID.randomUUID(), "CONFIRMADO").admiteUbicaciones()).isFalse();
        assertThat(new PedidoConsultado(UUID.randomUUID(), "ENTREGADO").admiteUbicaciones()).isFalse();
    }
}
