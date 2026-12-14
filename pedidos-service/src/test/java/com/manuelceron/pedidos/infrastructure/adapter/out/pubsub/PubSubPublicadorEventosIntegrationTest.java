package com.manuelceron.pedidos.infrastructure.adapter.out.pubsub;

import com.google.api.gax.core.NoCredentialsProvider;
import com.google.api.gax.grpc.GrpcTransportChannel;
import com.google.api.gax.rpc.FixedTransportChannelProvider;
import com.google.api.gax.rpc.TransportChannelProvider;
import com.google.cloud.pubsub.v1.Publisher;
import com.google.cloud.pubsub.v1.SubscriptionAdminClient;
import com.google.cloud.pubsub.v1.SubscriptionAdminSettings;
import com.google.cloud.pubsub.v1.TopicAdminClient;
import com.google.cloud.pubsub.v1.TopicAdminSettings;
import com.google.pubsub.v1.PubsubMessage;
import com.google.pubsub.v1.ReceivedMessage;
import com.google.pubsub.v1.Subscription;
import com.google.pubsub.v1.SubscriptionName;
import com.google.pubsub.v1.TopicName;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.gcloud.PubSubEmulatorContainer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The GCP adapter against Google's Pub/Sub emulator: no Spring, no cloud account. */
class PubSubPublicadorEventosIntegrationTest {

    private static final String PROYECTO = "demo";
    private static final PubSubEmulatorContainer EMULADOR =
            new PubSubEmulatorContainer("gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators");

    private static ManagedChannel canal;
    private static TopicAdminClient topics;
    private static SubscriptionAdminClient suscripciones;

    private String topic;
    private Publisher publisher;
    private PubSubPublicadorEventos adapter;

    @BeforeAll
    static void arrancar() throws Exception {
        EMULADOR.start();
        canal = ManagedChannelBuilder.forTarget(EMULADOR.getEmulatorEndpoint()).usePlaintext().build();
        TransportChannelProvider transporte = FixedTransportChannelProvider.create(GrpcTransportChannel.create(canal));
        topics = TopicAdminClient.create(TopicAdminSettings.newBuilder()
                .setTransportChannelProvider(transporte).setCredentialsProvider(NoCredentialsProvider.create()).build());
        suscripciones = SubscriptionAdminClient.create(SubscriptionAdminSettings.newBuilder()
                .setTransportChannelProvider(transporte).setCredentialsProvider(NoCredentialsProvider.create()).build());
    }

    @AfterAll
    static void parar() {
        topics.close();
        suscripciones.close();
        canal.shutdownNow();
        EMULADOR.stop();
    }

    @BeforeEach
    void nuevoTopic() throws Exception {
        topic = "pedidos-eventos-" + UUID.randomUUID();
        publisher = PubSubConfig.publisher(PROYECTO, topic, EMULADOR.getEmulatorEndpoint());
        adapter = new PubSubPublicadorEventos(publisher);
    }

    @AfterEach
    void cerrar() {
        publisher.shutdown();
    }

    private SubscriptionName suscribir() {
        SubscriptionName nombre = SubscriptionName.of(PROYECTO, "test-" + UUID.randomUUID());
        suscripciones.createSubscription(Subscription.newBuilder()
                .setName(nombre.toString())
                .setTopic(TopicName.of(PROYECTO, topic).toString())
                .setEnableMessageOrdering(true)
                .build());
        return nombre;
    }

    private List<PubsubMessage> recibir(SubscriptionName suscripcion, int esperados) {
        List<PubsubMessage> recibidos = new ArrayList<>();
        long limite = System.currentTimeMillis() + 10_000;
        while (recibidos.size() < esperados && System.currentTimeMillis() < limite) {
            List<ReceivedMessage> lote = suscripciones.pull(suscripcion, 10).getReceivedMessagesList();
            lote.forEach(m -> recibidos.add(m.getMessage()));
            if (!lote.isEmpty()) {
                suscripciones.acknowledge(suscripcion, lote.stream().map(ReceivedMessage::getAckId).toList());
            }
        }
        return recibidos;
    }

    @Test
    void losEventosDeUnPedidoLleganEnOrdenConSuOrderingKey() {
        topics.createTopic(TopicName.of(PROYECTO, topic));
        SubscriptionName suscripcion = suscribir();

        adapter.publicar("pedido-1", "{\"tipo\":\"PedidoCreado\"}");
        adapter.publicar("pedido-1", "{\"tipo\":\"EstadoPedidoCambiado\"}");

        assertThat(recibir(suscripcion, 2))
                .extracting(m -> m.getData().toStringUtf8(), PubsubMessage::getOrderingKey)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("{\"tipo\":\"PedidoCreado\"}", "pedido-1"),
                        org.assertj.core.groups.Tuple.tuple("{\"tipo\":\"EstadoPedidoCambiado\"}", "pedido-1"));
    }

    @Test
    void trasUnFalloLaOrderingKeySeReanudaYElReintentoSale() {
        // the topic does not exist yet: Pub/Sub rejects the message and pauses the key "pedido-2"
        assertThatThrownBy(() -> adapter.publicar("pedido-2", "{\"tipo\":\"PedidoCreado\"}"))
                .isInstanceOf(IllegalStateException.class);

        topics.createTopic(TopicName.of(PROYECTO, topic));
        SubscriptionName suscripcion = suscribir();

        // the relay's retry: without resumePublish this would fail at once, the key would stay paused
        adapter.publicar("pedido-2", "{\"tipo\":\"PedidoCreado\"}");
        assertThat(recibir(suscripcion, 1)).extracting(m -> m.getData().toStringUtf8()).containsExactly("{\"tipo\":\"PedidoCreado\"}");
    }
}
