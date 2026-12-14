package com.manuelceron.pedidos.infrastructure.adapter.out.pubsub;

import com.google.cloud.pubsub.v1.Publisher;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import com.manuelceron.pedidos.infrastructure.adapter.out.outbox.PublicadorEventos;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** The same contract as the Kafka adapter, on Google Cloud Pub/Sub. The outbox relay does not know which one runs. */
@Component
@Profile("gcp")
class PubSubPublicadorEventos implements PublicadorEventos {

    private final Publisher publisher;

    PubSubPublicadorEventos(Publisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publicar(String clave, String json) {
        PubsubMessage mensaje = PubsubMessage.newBuilder()
                .setData(ByteString.copyFromUtf8(json))
                .setOrderingKey(clave) // order id, like the Kafka key
                .build();
        // After a failure Pub/Sub pauses the ordering key so nothing overtakes the lost message. The relay sends one
        // event at a time and waits for its ack, so nothing can be queued behind it: un-pause before every attempt.
        // (Un-pausing only after the failure races with the client library, which may pause the key a moment later.)
        publisher.resumePublish(clave);
        try {
            publisher.publish(mensaje).get(10, TimeUnit.SECONDS); // wait for Pub/Sub's ack, as with Kafka
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Pub/Sub no confirmó el evento del pedido " + clave, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrumpido publicando el evento del pedido " + clave, e);
        }
    }
}
