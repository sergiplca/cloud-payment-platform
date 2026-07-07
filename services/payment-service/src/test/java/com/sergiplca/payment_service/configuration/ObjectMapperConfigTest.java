package com.sergiplca.payment_service.configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ObjectMapperConfigTest {

    private final ObjectMapper objectMapper = new ObjectMapperConfig().objectMapper();

    private record InstantHolder(Instant timestamp) {}

    @Test
    void givenInstantFieldWhenSerializingThenWrittenAsIso8601StringNotTimestamp() throws Exception {

        String json = objectMapper.writeValueAsString(new InstantHolder(Instant.parse("2026-01-01T10:15:30Z")));

        assertThat(json).contains("\"2026-01-01T10:15:30Z\"");
    }
}