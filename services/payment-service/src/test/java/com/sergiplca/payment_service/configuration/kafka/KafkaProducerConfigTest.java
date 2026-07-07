package com.sergiplca.payment_service.configuration.kafka;

import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class KafkaProducerConfigTest {

    @Test
    void givenBootstrapAddressWhenProducerFactoryThenConfiguredWithBootstrapAndSerializers() {

        var config = new KafkaProducerConfig();
        ReflectionTestUtils.setField(config, "bootstrapAddress", "kafka:9092");

        var producerFactory = config.producerFactory();

        assertThat(producerFactory.getConfigurationProperties())
            .containsEntry(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "kafka:9092")
            .containsEntry(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class)
            .containsEntry(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, JacksonJsonSerializer.class);
    }

    @Test
    void givenBootstrapAddressWhenKafkaTemplateThenUsesConfiguredProducerFactory() {

        var config = new KafkaProducerConfig();
        ReflectionTestUtils.setField(config, "bootstrapAddress", "kafka:9092");

        var kafkaTemplate = config.kafkaTemplate();

        assertThat(kafkaTemplate.getProducerFactory().getConfigurationProperties())
            .containsEntry(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "kafka:9092");
    }
}