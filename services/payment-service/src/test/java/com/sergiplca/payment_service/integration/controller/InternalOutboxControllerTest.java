package com.sergiplca.payment_service.integration.controller;

import com.sergiplca.payment_service.integration.configuration.AbstractIntegrationTest;
import com.sergiplca.payment_service.integration.configuration.IntegrationTest;
import com.sergiplca.payment_service.model.entity.OutboxEvent;
import com.sergiplca.payment_service.repository.OutboxRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@AutoConfigureMockMvc
@Sql(scripts = "/fixtures/sql/delete.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class InternalOutboxControllerTest extends AbstractIntegrationTest {

    private static final String SECRET = "super-secret-which-no-one-should-ever-know";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OutboxRepository outboxRepository;

    @Test
    void givenNoTokenWhenListStuckOutboxEventsThenUnauthorized() throws Exception {

        mockMvc.perform(get("/internal/outbox/stuck").param("minAgeInSeconds", "0"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void givenTokenWithoutOpsReadScopeWhenListStuckOutboxEventsThenForbidden() throws Exception {

        mockMvc.perform(get("/internal/outbox/stuck")
                .param("minAgeInSeconds", "0")
                .header("Authorization", "Bearer " + userToken()))
            .andExpect(status().isForbidden());
    }

    @Test
    void givenOpsReadTokenWhenListStuckOutboxEventsThenStuckEventsAreReturnedWithoutPayload() throws Exception {

        var stale = outboxRepository.save(buildOutboxEvent(Instant.now().minusSeconds(120)));
        outboxRepository.save(buildOutboxEvent(Instant.now()));

        mockMvc.perform(get("/internal/outbox/stuck")
                .param("minAgeInSeconds", "60")
                .header("Authorization", "Bearer " + opsReadToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id", equalTo(stale.getId().intValue())))
            .andExpect(jsonPath("$[0].payload").doesNotExist())
            .andExpect(jsonPath("$[0].ageInSeconds", greaterThanOrEqualTo(120)));
    }

    private OutboxEvent buildOutboxEvent(Instant creationTimestamp) {

        var event = new OutboxEvent();
        event.setPayload("{}");
        event.setEventType("PAYMENT");
        event.setDestinationTopic("payments.payment.created");
        event.setCreationTimestamp(creationTimestamp);

        return event;
    }

    private String userToken() {

        return Jwts.builder()
            .subject("armin")
            .claim("roles", List.of("USER"))
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
            .compact();
    }

    private String opsReadToken() {

        return Jwts.builder()
            .subject("payment-ops-mcp-server")
            .claim("scope", "ops:read")
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 60000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
            .compact();
    }
}
