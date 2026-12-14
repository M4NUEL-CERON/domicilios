package com.manuelceron.pedidos.infrastructure.adapter.out.outbox;

import com.jayway.jsonpath.JsonPath;
import com.manuelceron.pedidos.PruebaDeIntegracion;
import com.manuelceron.pedidos.application.port.in.CambiarEstadoPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.CrearPedidoUseCase;
import com.manuelceron.pedidos.application.port.in.GestionarCatalogoUseCase;
import com.manuelceron.pedidos.domain.model.Actor;
import com.manuelceron.pedidos.domain.model.EstadoPedido;
import com.manuelceron.pedidos.domain.model.Pedido;
import com.manuelceron.pedidos.domain.model.Producto;
import com.manuelceron.pedidos.domain.model.Rol;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.ConsumerFactory;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** From the use case to a real Kafka: the event is saved with the order and published once. */
class OutboxKafkaIntegrationTest extends PruebaDeIntegracion {

    @Autowired
    CrearPedidoUseCase crearPedido;
    @Autowired
    CambiarEstadoPedidoUseCase cambiarEstado;
    @Autowired
    GestionarCatalogoUseCase catalogo;
    @Autowired
    OutboxRelay relay;
    @Autowired
    OutboxRepository outbox;
    @Autowired
    ConsumerFactory<String, String> consumers;
    @Value("${app.kafka.topic-pedidos}")
    String topic;

    private List<OutboxEvento> delPedido(UUID pedidoId) {
        return outbox.findAll().stream().filter(e -> e.agregadoId.equals(pedidoId)).toList();
    }

    /** Reads the whole topic for a few seconds and keeps the messages whose key is this order. */
    private List<ConsumerRecord<String, String>> mensajesDe(UUID pedidoId, int esperados) {
        Properties desdeElInicio = new Properties();
        desdeElInicio.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        List<ConsumerRecord<String, String>> encontrados = new ArrayList<>();
        try (Consumer<String, String> consumer = consumers.createConsumer("test-" + UUID.randomUUID(), null, null, desdeElInicio)) {
            consumer.subscribe(List.of(topic));
            long limite = System.currentTimeMillis() + 15_000;
            // after reaching the expected count, keep reading 2 more seconds so a duplicate would show up
            long hastaDondeLeer = limite;
            while (System.currentTimeMillis() < hastaDondeLeer) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> {
                    if (pedidoId.toString().equals(r.key())) encontrados.add(r);
                });
                if (encontrados.size() >= esperados && hastaDondeLeer == limite) hastaDondeLeer = System.currentTimeMillis() + 2_000;
            }
        }
        return encontrados;
    }

    @Test
    void cadaCambioDelPedidoLlegaAKafkaUnaSolaVezYEnOrden() {
        Producto sancocho = catalogo.crear(nuevoRestaurante(), "Sancocho", new BigDecimal("30000"));
        Pedido pedido = crearPedido.crear(UUID.randomUUID(), sancocho.restauranteId(),
                List.of(new CrearPedidoUseCase.Linea(sancocho.id(), 1)));
        cambiarEstado.cambiarEstado(pedido.id(), EstadoPedido.CONFIRMADO, new Actor(pedido.restauranteId(), Rol.RESTAURANTE));

        // saved together with the order, not yet published
        assertThat(delPedido(pedido.id())).hasSize(2).allSatisfy(e -> assertThat(e.publicadoEn).isNull());

        relay.publicarPendientes();
        relay.publicarPendientes(); // nothing pending any more: no duplicates

        List<ConsumerRecord<String, String>> mensajes = mensajesDe(pedido.id(), 2);
        assertThat(mensajes).extracting(r -> (String) JsonPath.read(r.value(), "$.tipo"))
                .containsExactly("PedidoCreado", "EstadoPedidoCambiado");
        assertThat((String) JsonPath.read(mensajes.get(1).value(), "$.estado")).isEqualTo("CONFIRMADO");
        assertThat(delPedido(pedido.id())).allSatisfy(e -> assertThat(e.publicadoEn).isNotNull());
    }
}
