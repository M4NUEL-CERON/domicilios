package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/**
 * Moves pending events from the outbox table to the broker, oldest first.
 * Delivery is at-least-once: if the broker confirms but the commit fails, the event goes out again next run,
 * which is why consumers must be idempotent.
 */
@Component
class OutboxRelay {

    private static final int LOTE = 100;

    private final OutboxRepository outbox;
    private final PublicadorEventos publicador;
    private final Clock clock;

    OutboxRelay(OutboxRepository outbox, PublicadorEventos publicador, Clock clock) {
        this.outbox = outbox;
        this.publicador = publicador;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.outbox.intervalo}", initialDelayString = "${app.outbox.intervalo}")
    @Transactional
    public int publicarPendientes() {
        List<OutboxEvento> pendientes = outbox.bloquearPendientes(LOTE);
        for (OutboxEvento evento : pendientes) {
            // one at a time and in order: a failure stops the batch, so a later event never overtakes an earlier one
            publicador.publicar(evento.agregadoId.toString(), evento.payload);
            evento.publicadoEn = clock.instant();
        }
        return pendientes.size();
    }
}
