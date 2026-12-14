package com.manuelceron.pedidos.infrastructure.adapter.out.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@Profile("!gcp")
class KafkaConfig {

    /** Created at startup if missing. 3 partitions = up to 3 consumers of one group reading in parallel. */
    @Bean
    NewTopic topicPedidos(@Value("${app.kafka.topic-pedidos}") String topic) {
        return TopicBuilder.name(topic).partitions(3).replicas(1).build();
    }
}
