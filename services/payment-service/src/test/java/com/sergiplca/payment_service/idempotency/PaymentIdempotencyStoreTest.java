package com.sergiplca.payment_service.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sergiplca.payment_service.exception.IdempotencyStoreException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static com.sergiplca.payment_service.fixtures.PaymentIdempotencyFixtures.getCompleteEntry;
import static com.sergiplca.payment_service.fixtures.PaymentIdempotencyFixtures.getProcessingEntry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentIdempotencyStoreTest {

    private static final String KEY = "key-1";
    private static final String PREFIXED_KEY = "idempotency:" + KEY;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private final ObjectMapper mapper = JsonMapper.builder()
        .addModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .build();

    private PaymentIdempotencyStore store;

    @BeforeEach
    void setUp() {

        lenient().when(redis.opsForValue()).thenReturn(valueOperations);
        store = new PaymentIdempotencyStore(redis, mapper);
    }

    @Test
    void givenNewKeyWhenSetIfAbsentThenWritesWithPrefixAndTtlAndReturnsTrue() {

        var entry = getProcessingEntry("hash-1");
        when(valueOperations.setIfAbsent(eq(PREFIXED_KEY), anyString(), eq(Duration.ofHours(24))))
            .thenReturn(true);

        boolean result = store.setIfAbsent(KEY, entry);

        assertTrue(result);

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOperations)
            .setIfAbsent(eq(PREFIXED_KEY), payloadCaptor.capture(), eq(Duration.ofHours(24)));
        assertThat(payloadCaptor.getValue()).contains("hash-1").contains("processing");
    }

    @Test
    void givenKeyAlreadyPresentWhenSetIfAbsentThenReturnsFalse() {

        when(valueOperations.setIfAbsent(eq(PREFIXED_KEY), anyString(), any())).thenReturn(false);

        boolean result = store.setIfAbsent(KEY, getProcessingEntry("hash-1"));

        assertEquals(false, result);
    }

    @Test
    void givenRedisFailureWhenSetIfAbsentThenIdempotencyStoreExceptionThrown() {

        when(valueOperations.setIfAbsent(eq(PREFIXED_KEY), anyString(), any()))
            .thenThrow(new RuntimeException("connection refused"));

        var entry = getProcessingEntry("hash-1");
        var ex = assertThrows(IdempotencyStoreException.class, () -> store.setIfAbsent(KEY, entry));

        assertEquals("Failed to write idempotency key", ex.getMessage());
        assertThat(ex.getCause()).hasMessage("connection refused");
    }

    @Test
    void givenExistingKeyWithPositiveRemainingTtlWhenUpdateThenPreservesRemainingTtl() {

        when(redis.getExpire(PREFIXED_KEY, TimeUnit.MILLISECONDS)).thenReturn(3_600_000L);

        store.update(KEY, getCompleteEntry("hash-1", "{}", 201));

        verify(valueOperations)
            .set(eq(PREFIXED_KEY), anyString(), eq(Duration.ofMillis(3_600_000L)));
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -2L})
    @NullSource
    void givenExpiredOrMissingKeyTtlWhenUpdateThenFallsBackToFreshTtl(Long remainingTtlMillis) {

        when(redis.getExpire(PREFIXED_KEY, TimeUnit.MILLISECONDS)).thenReturn(remainingTtlMillis);

        store.update(KEY, getCompleteEntry("hash-1", "{}", 201));

        verify(valueOperations)
            .set(eq(PREFIXED_KEY), anyString(), eq(Duration.ofHours(24)));
    }

    @Test
    void givenRedisFailureWhenUpdateThenIdempotencyStoreExceptionThrown() {

        when(redis.getExpire(PREFIXED_KEY, TimeUnit.MILLISECONDS)).thenReturn(3_600_000L);
        doThrow(new RuntimeException("connection refused"))
            .when(valueOperations).set(eq(PREFIXED_KEY), anyString(), any(Duration.class));

        var entry = getCompleteEntry("hash-1", "{}", 201);
        var ex = assertThrows(IdempotencyStoreException.class, () -> store.update(KEY, entry));

        assertEquals("Failed to update idempotency key", ex.getMessage());
    }

    @Test
    void givenExistingKeyWhenGetThenReturnsDeserializedEntry() throws Exception {

        var entry = getCompleteEntry("hash-1", "{}", 201);
        when(valueOperations.get(PREFIXED_KEY)).thenReturn(mapper.writeValueAsString(entry));

        var result = store.get(KEY);

        assertThat(result).contains(entry);
    }

    @Test
    void givenMissingKeyWhenGetThenReturnsEmptyOptional() {

        when(valueOperations.get(PREFIXED_KEY)).thenReturn(null);

        var result = store.get(KEY);

        assertThat(result).isEmpty();
    }

    @Test
    void givenMalformedJsonWhenGetThenIdempotencyStoreExceptionThrown() {

        when(valueOperations.get(PREFIXED_KEY)).thenReturn("not-json");

        var ex = assertThrows(IdempotencyStoreException.class, () -> store.get(KEY));

        assertEquals("Failed to read idempotency key", ex.getMessage());
    }

    @Test
    void givenRedisFailureWhenGetThenIdempotencyStoreExceptionThrown() {

        when(valueOperations.get(PREFIXED_KEY)).thenThrow(new RuntimeException("connection refused"));

        var ex = assertThrows(IdempotencyStoreException.class, () -> store.get(KEY));

        assertEquals("Failed to read idempotency key", ex.getMessage());
    }
}
