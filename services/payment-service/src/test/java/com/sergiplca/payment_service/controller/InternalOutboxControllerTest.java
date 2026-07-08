package com.sergiplca.payment_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sergiplca.payment_service.idempotency.PaymentIdempotencyStore;
import com.sergiplca.payment_service.model.dto.OutboxEventResponseDto;
import com.sergiplca.payment_service.service.outbox.OutboxService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InternalOutboxController.class)
class InternalOutboxControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OutboxService outboxService;

    @MockitoBean
    private PaymentIdempotencyStore paymentIdempotencyStore;

    @MockitoBean
    private ObjectMapper filterObjectMapper;

    @Test
    void givenStuckOutboxEventsWhenListStuckOutboxEventsThenTheyAreReturned() throws Exception {

        var responseDto = new OutboxEventResponseDto();
        responseDto.setId(1L);
        responseDto.setEventType("PAYMENT");
        responseDto.setDestinationTopic("payments.payment.created");
        responseDto.setCreationTimestamp(Instant.parse("2026-07-08T10:00:00Z"));
        responseDto.setAgeInSeconds(300L);

        when(outboxService.listStuckOutboxEvents(60, 50)).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/internal/outbox/stuck").param("minAgeInSeconds", "60"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id", equalTo(1)))
            .andExpect(jsonPath("$[0].eventType", equalTo("PAYMENT")))
            .andExpect(jsonPath("$[0].ageInSeconds", equalTo(300)))
            .andExpect(jsonPath("$[0].payload").doesNotExist());
    }

    @Test
    void givenCustomLimitWhenListStuckOutboxEventsThenItIsPassedToTheService() throws Exception {

        when(outboxService.listStuckOutboxEvents(60, 10)).thenReturn(List.of());

        mockMvc.perform(get("/internal/outbox/stuck")
                .param("minAgeInSeconds", "60")
                .param("limit", "10"))
            .andExpect(status().isOk());
    }

    @Test
    void givenNegativeMinAgeInSecondsWhenListStuckOutboxEventsThenBadRequest() throws Exception {

        mockMvc.perform(get("/internal/outbox/stuck").param("minAgeInSeconds", "-1"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void givenLimitAboveMaxWhenListStuckOutboxEventsThenBadRequest() throws Exception {

        mockMvc.perform(get("/internal/outbox/stuck")
                .param("minAgeInSeconds", "60")
                .param("limit", "501"))
            .andExpect(status().isBadRequest());
    }
}
