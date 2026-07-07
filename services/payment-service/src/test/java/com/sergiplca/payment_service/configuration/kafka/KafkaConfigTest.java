package com.sergiplca.payment_service.configuration.kafka;

import org.apache.kafka.clients.admin.AdminClientConfig;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class KafkaConfigTest {

    @Test
    void givenBootstrapAddressWhenKafkaAdminThenConfiguredWithBootstrapServers() {

        var config = new KafkaConfig();
        ReflectionTestUtils.setField(config, "bootstrapAddress", "kafka:9092");

        var kafkaAdmin = config.kafkaAdmin();

        assertThat(kafkaAdmin.getConfigurationProperties())
            .containsEntry(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, "kafka:9092");
    }
}