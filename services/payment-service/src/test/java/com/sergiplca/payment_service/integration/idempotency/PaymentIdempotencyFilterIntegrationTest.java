package com.sergiplca.payment_service.integration.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sergiplca.payment_service.client.OrderClient;
import com.sergiplca.payment_service.integration.configuration.AbstractIntegrationTest;
import com.sergiplca.payment_service.integration.configuration.IntegrationTest;
import com.sergiplca.payment_service.integration.configuration.TestJwtSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.sergiplca.payment_service.fixtures.OrderFixtures.getOrderResponseDto;
import static com.sergiplca.payment_service.fixtures.PaymentFixtures.getPaymentRequestDto;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@AutoConfigureMockMvc
@Sql(scripts = "/fixtures/sql/delete.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class PaymentIdempotencyFilterIntegrationTest extends AbstractIntegrationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @MockitoBean
    private OrderClient orderClient;

    @Test
    void givenValidIdempotencyKeyWhenPaymentCreatedThenEntryPersistedInRedisWithTtl() throws Exception {

        var key = UUID.randomUUID().toString();
        when(orderClient.getOrder(1L)).thenReturn(ResponseEntity.ok(getOrderResponseDto(1L)));

        mockMvc.perform(post("/v1/payments")
                .header("Authorization", "Bearer " + TestJwtSupport.token(1L))
                .header("Idempotency-Key", key)
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(getPaymentRequestDto())))
            .andExpect(status().isCreated());

        Long ttlMillis = redisTemplate.getExpire("idempotency:" + key, TimeUnit.MILLISECONDS);

        assertThat(ttlMillis).isNotNull();
        assertThat(ttlMillis).isPositive().isLessThanOrEqualTo(Duration.ofHours(24).toMillis());
    }

    @Test
    void givenSameIdempotencyKeyAndBodyWhenPostedTwiceThenSecondResponseIsReplayedAndOrderClientCalledOnce()
        throws Exception {

        var key = UUID.randomUUID().toString();
        var body = objectMapper.writeValueAsString(getPaymentRequestDto());
        when(orderClient.getOrder(1L)).thenReturn(ResponseEntity.ok(getOrderResponseDto(1L)));

        var first = mockMvc.perform(post("/v1/payments")
                .header("Authorization", "Bearer " + TestJwtSupport.token(1L))
                .header("Idempotency-Key", key)
                .contentType("application/json")
                .content(body))
            .andExpect(status().isCreated())
            .andReturn().getResponse();

        var second = mockMvc.perform(post("/v1/payments")
                .header("Authorization", "Bearer " + TestJwtSupport.token(1L))
                .header("Idempotency-Key", key)
                .contentType("application/json")
                .content(body))
            .andReturn().getResponse();

        assertEquals(first.getStatus(), second.getStatus());
        assertEquals(first.getContentAsString(), second.getContentAsString());
        assertEquals("true", second.getHeader("Idempotent-Replayed"));
        verify(orderClient, times(1)).getOrder(1L);
    }

    @Test
    void givenConcurrentRequestsWithSameIdempotencyKeyWhenPostedSimultaneouslyThenExactlyOneSucceeds()
        throws Exception {

        var key = UUID.randomUUID().toString();
        var body = objectMapper.writeValueAsString(getPaymentRequestDto());
        when(orderClient.getOrder(1L)).thenReturn(ResponseEntity.ok(getOrderResponseDto(1L)));

        var barrier = new CyclicBarrier(2);
        Callable<Integer> postPayment = () -> {

            barrier.await();

            return mockMvc.perform(post("/v1/payments")
                    .header("Authorization", "Bearer " + TestJwtSupport.token(1L))
                    .header("Idempotency-Key", key)
                    .contentType("application/json")
                    .content(body))
                .andReturn().getResponse().getStatus();
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            List<Future<Integer>> futures = executor.invokeAll(List.of(postPayment, postPayment));
            List<Integer> statuses = List.of(futures.get(0).get(), futures.get(1).get());

            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdown();
        }
    }
}
