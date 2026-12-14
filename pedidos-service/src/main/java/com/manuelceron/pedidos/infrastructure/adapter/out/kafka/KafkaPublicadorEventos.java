package com.manuelceron.pedidos.infrastructure.adapter.out.kafka;

import com.manuelceron.pedidos.infrastructure.adapter.out.outbox.PublicadorEventos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
@Profile("!gcp") // locally and in docker compose; on GCP the Pub/Sub adapter takes its place
class KafkaPublicadorEventos implements PublicadorEventos {

    private final KafkaTemplate<String, String> kafka;
    private final String topic;

    KafkaPublicadorEventos(KafkaTemplate<String, String> kafka, @Value("${app.kafka.topic-pedidos}") String topic) {
        this.kafka = kafka;
        this.topic = topic;
    }

    /** Key = order id: all events of one order land in the same partition, so consumers read them in order. */
    @Override
    public void publicar(String clave, String json) {
        kafka.send(topic, clave, json).orTimeout(10, TimeUnit.SECONDS).join();
    }
}
