package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    private static final Instant AHORA = Instant.parse("2026-12-11T15:00:00Z");

    @Mock
    OutboxRepository outbox;
    @Mock
    PublicadorEventos publicador;

    private OutboxRelay relay() {
        return new OutboxRelay(outbox, publicador, Clock.fixed(AHORA, ZoneOffset.UTC));
    }

    private static OutboxEvento evento(String payload) {
        return new OutboxEvento(UUID.randomUUID(), UUID.randomUUID(), "PedidoCreado", payload, AHORA);
    }

    @Test
    void publicaEnOrdenConLaClaveDelPedidoYMarcaCadaUno() {
        OutboxEvento primero = evento("{\"n\":1}"), segundo = evento("{\"n\":2}");
        when(outbox.bloquearPendientes(100)).thenReturn(List.of(primero, segundo));

        assertThat(relay().publicarPendientes()).isEqualTo(2);

        InOrder orden = inOrder(publicador);
        orden.verify(publicador).publicar(primero.agregadoId.toString(), "{\"n\":1}");
        orden.verify(publicador).publicar(segundo.agregadoId.toString(), "{\"n\":2}");
        assertThat(primero.publicadoEn).isEqualTo(AHORA);
        assertThat(segundo.publicadoEn).isEqualTo(AHORA);
    }

    @Test
    void siElBrokerFallaSeDetieneYElEventoQuedaPendiente() {
        OutboxEvento primero = evento("{\"n\":1}"), segundo = evento("{\"n\":2}");
        when(outbox.bloquearPendientes(100)).thenReturn(List.of(primero, segundo));
        doThrow(new IllegalStateException("Kafka caído")).when(publicador).publicar(anyString(), anyString());

        // the exception rolls the transaction back in the real app, so the rows stay pending for the next run
        assertThatThrownBy(() -> relay().publicarPendientes()).isInstanceOf(IllegalStateException.class);

        verify(publicador).publicar(anyString(), anyString()); // never tried the second one
        assertThat(primero.publicadoEn).isNull();
        assertThat(segundo.publicadoEn).isNull();
    }
}
