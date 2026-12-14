package com.manuelceron.pedidos.infrastructure.adapter.out.pubsub;

import com.google.api.gax.core.NoCredentialsProvider;
import com.google.api.gax.grpc.GrpcTransportChannel;
import com.google.api.gax.rpc.FixedTransportChannelProvider;
import com.google.cloud.pubsub.v1.Publisher;
import com.google.pubsub.v1.TopicName;
import io.grpc.ManagedChannelBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.io.IOException;

@Configuration
@Profile("gcp")
class PubSubConfig {

    /** On Cloud Run the credentials come from the service's own identity: no key file anywhere. */
    @Bean(destroyMethod = "shutdown")
    Publisher publisherPedidos(@Value("${app.pubsub.proyecto}") String proyecto,
                               @Value("${app.pubsub.topic}") String topic,
                               @Value("${app.pubsub.emulador:}") String emulador) throws IOException {
        return publisher(proyecto, topic, emulador);
    }

    /** emulador = "host:port" of the Pub/Sub emulator (tests, local runs); empty = the real Pub/Sub. */
    static Publisher publisher(String proyecto, String topic, String emulador) throws IOException {
        Publisher.Builder builder = Publisher.newBuilder(TopicName.of(proyecto, topic))
                // same guarantee as the Kafka key: messages with the same ordering key arrive in order
                .setEnableMessageOrdering(true);
        if (!emulador.isBlank()) {
            builder.setChannelProvider(FixedTransportChannelProvider.create(
                            GrpcTransportChannel.create(ManagedChannelBuilder.forTarget(emulador).usePlaintext().build())))
                    .setCredentialsProvider(NoCredentialsProvider.create());
        }
        return builder.build();
    }
}
