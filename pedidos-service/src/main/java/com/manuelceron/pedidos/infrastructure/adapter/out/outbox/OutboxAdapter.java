package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

import com.manuelceron.pedidos.application.port.out.EventosPedidoPort;
import com.manuelceron.pedidos.domain.event.EventoPedido;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Output port for events: instead of calling the broker, it writes a row in the caller's transaction. */
@Component
class OutboxAdapter implements EventosPedidoPort {

    private final EntityManager em;
    private final JsonMapper json;

    OutboxAdapter(EntityManager em, JsonMapper json) {
        this.em = em;
        this.json = json;
    }

    @Override
    public void registrar(EventoPedido evento) {
        // persist, not save: the id is new by definition, so no SELECT before the INSERT
        em.persist(new OutboxEvento(evento.eventoId(), evento.pedidoId(), evento.tipo(),
                json.writeValueAsString(evento), evento.ocurridoEn()));
    }
}
