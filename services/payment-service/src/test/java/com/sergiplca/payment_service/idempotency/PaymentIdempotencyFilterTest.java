package com.sergiplca.payment_service.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sergiplca.payment_service.exception.IdempotencyStoreException;
import com.sergiplca.payment_service.model.dto.PaymentIdempotencyEntry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static com.sergiplca.payment_service.fixtures.PaymentIdempotencyFixtures.getCompleteEntry;
import static com.sergiplca.payment_service.fixtures.PaymentIdempotencyFixtures.getProcessingEntry;
import static com.sergiplca.payment_service.fixtures.PaymentIdempotencyFixtures.sha256Hex;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentIdempotencyFilterTest {

    private static final String HEADER = "Idempotency-Key";
    private static final String KEY = "key-1";
    private static final byte[] EMPTY_BODY_HASH_SOURCE = new byte[0];

    @Mock
    private PaymentIdempotencyStore store;

    private final ObjectMapper mapper = JsonMapper.builder()
        .addModule(new JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
        .build();

    @Mock
    private FilterChain chain;

    private PaymentIdempotencyFilter filter;

    @BeforeEach
    void setUp() {

        filter = new PaymentIdempotencyFilter(store, mapper);
    }

    @Test
    void givenPostRequestToPaymentsPathWhenShouldNotFilterThenFalse() {

        var request = new MockHttpServletRequest("POST", "/v1/payments");

        assertEquals(false, filter.shouldNotFilter(request));
    }

    @Test
    void givenGetRequestToPaymentsPathWhenShouldNotFilterThenTrue() {

        var request = new MockHttpServletRequest("GET", "/v1/payments");

        assertEquals(true, filter.shouldNotFilter(request));
    }

    @Test
    void givenPostRequestToDifferentPathWhenShouldNotFilterThenTrue() {

        var request = new MockHttpServletRequest("POST", "/v1/orders");

        assertEquals(true, filter.shouldNotFilter(request));
    }

    @Test
    void givenLowercasePostMethodToPaymentsPathWhenShouldNotFilterThenFalse() {

        var request = new MockHttpServletRequest("post", "/v1/payments");

        assertEquals(false, filter.shouldNotFilter(request));
    }

    @Test
    void givenMissingIdempotencyKeyHeaderWhenFilterThenBadRequest() throws Exception {

        var request = new MockHttpServletRequest("POST", "/v1/payments");
        var response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, chain);

        assertEquals(400, response.getStatus());
        assertEquals("application/json", response.getContentType());
        assertThat(response.getContentAsString()).contains("Idempotency-Key header is missing");
        verifyNoInteractions(chain, store);
    }

    @Test
    void givenEmptyIdempotencyKeyHeaderWhenFilterThenTreatedAsLiteralKey() throws Exception {

        // Known edge case: an empty header value is not caught by the `== null` check, so it's
        // accepted as a literal key. Locked in here as documentation of current behaviour.
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, "");
        request.setContent("{}".getBytes(StandardCharsets.UTF_8));
        var response = new MockHttpServletResponse();

        when(store.get("")).thenReturn(Optional.empty());
        when(store.setIfAbsent(eq(""), any())).thenReturn(true);

        filter.doFilterInternal(request, response, chain);

        // The empty-string key is not rejected as "missing" - the request proceeds normally.
        verify(store).get("");
        verify(store).setIfAbsent(eq(""), any());
        verify(chain).doFilter(any(), any());
        verify(store).update(eq(""), any());
    }

    @Test
    void givenExistingEntryWithDifferentRequestHashWhenFilterThenUnprocessableContent() throws Exception {

        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent("{\"amount\":10}".getBytes(StandardCharsets.UTF_8));
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.of(getProcessingEntry("a-different-hash")));

        filter.doFilterInternal(request, response, chain);

        assertEquals(422, response.getStatus());
        assertThat(response.getContentAsString()).contains("reused with a different request body");
        verifyNoInteractions(chain);
    }

    @Test
    void givenExistingProcessingEntryWithMatchingHashWhenFilterThenConflict() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.of(getProcessingEntry(sha256Hex(body))));

        filter.doFilterInternal(request, response, chain);

        assertEquals(409, response.getStatus());
        assertThat(response.getContentAsString()).contains("already being processed");
        verifyNoInteractions(chain);
    }

    @Test
    void givenExistingCompleteEntryWithMatchingHashWhenFilterThenReplayResponse() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        var storedEntry = getCompleteEntry(sha256Hex(body), "{\"paymentId\":1,\"status\":\"CREATED\"}", 201);
        when(store.get(KEY)).thenReturn(Optional.of(storedEntry));

        filter.doFilterInternal(request, response, chain);

        assertEquals(201, response.getStatus());
        assertEquals("application/json", response.getContentType());
        assertEquals("{\"paymentId\":1,\"status\":\"CREATED\"}", response.getContentAsString());
        assertEquals("true", response.getHeader("Idempotent-Replayed"));
        verifyNoInteractions(chain);
    }

    @Test
    void givenExistingCompleteEntryWithErrorStatusWhenFilterThenReplayOriginalErrorStatusUnchanged() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        var storedEntry = getCompleteEntry(sha256Hex(body), "{\"status\":422,\"message\":\"bad input\"}", 422);
        when(store.get(KEY)).thenReturn(Optional.of(storedEntry));

        filter.doFilterInternal(request, response, chain);

        assertEquals(422, response.getStatus());
        assertEquals("{\"status\":422,\"message\":\"bad input\"}", response.getContentAsString());
        assertEquals("true", response.getHeader("Idempotent-Replayed"));
    }

    @Test
    void givenNonEmptyRequestBodyWhenFilterThenComputedHashReflectsActualBodyNotEmptyString() throws Exception {

        var body = "{\"amount\":10,\"currency\":\"EUR\"}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.empty());
        when(store.setIfAbsent(eq(KEY), any())).thenReturn(true);

        filter.doFilterInternal(request, response, chain);

        ArgumentCaptor<PaymentIdempotencyEntry> captor = ArgumentCaptor.forClass(PaymentIdempotencyEntry.class);
        verify(store).setIfAbsent(eq(KEY), captor.capture());

        String expectedHash = sha256Hex(body);
        String emptyBodyHash = sha256Hex(EMPTY_BODY_HASH_SOURCE);

        assertEquals(expectedHash, captor.getValue().requestHash());
        assertThat(captor.getValue().requestHash()).isNotEqualTo(emptyBodyHash);
    }

    @Test
    void givenNoExistingEntryAndSetIfAbsentSucceedsWhenFilterThenChainInvokedAndResponsePersisted() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.empty());
        when(store.setIfAbsent(eq(KEY), any())).thenReturn(true);

        doAnswer(invocation -> {

            var chainRequest = (jakarta.servlet.http.HttpServletRequest) invocation.getArgument(0);
            var chainResponse = (HttpServletResponse) invocation.getArgument(1);

            byte[] replayed = chainRequest.getInputStream().readAllBytes();
            assertEquals(body.length, replayed.length);

            chainResponse.setStatus(201);
            chainResponse.setContentType("application/json");
            chainResponse.getWriter().write("{\"paymentId\":1,\"status\":\"CREATED\"}");

            return null;
        }).when(chain).doFilter(any(), any());

        filter.doFilterInternal(request, response, chain);

        ArgumentCaptor<PaymentIdempotencyEntry> captor = ArgumentCaptor.forClass(PaymentIdempotencyEntry.class);
        verify(store).update(eq(KEY), captor.capture());

        assertEquals("complete", captor.getValue().status());
        assertEquals(201, captor.getValue().responseStatus());
        assertEquals("{\"paymentId\":1,\"status\":\"CREATED\"}", captor.getValue().response());

        assertEquals(201, response.getStatus());
        assertEquals("{\"paymentId\":1,\"status\":\"CREATED\"}", response.getContentAsString());
    }

    @Test
    void givenNoExistingEntryAndSetIfAbsentFailsWhenFilterThenConflict() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.empty());
        when(store.setIfAbsent(eq(KEY), any())).thenReturn(false);

        filter.doFilterInternal(request, response, chain);

        assertEquals(409, response.getStatus());
        assertThat(response.getContentAsString()).contains("already being processed");
        verifyNoInteractions(chain);
        verify(store, never()).update(anyString(), any());
    }

    @Test
    void givenStoreThrowsOnGetWhenFilterThenExceptionPropagates() {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenThrow(new IdempotencyStoreException("Failed to read idempotency key", new RuntimeException()));

        assertThrows(IdempotencyStoreException.class, () -> filter.doFilterInternal(request, response, chain));
        verifyNoInteractions(chain);
    }

    @Test
    void givenChainThrowsIOExceptionWhenFilterThenExceptionPropagatesWithoutUpdatingStore() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.empty());
        when(store.setIfAbsent(eq(KEY), any())).thenReturn(true);
        doThrow(new IOException("downstream failure")).when(chain).doFilter(any(), any());

        assertThrows(IOException.class, () -> filter.doFilterInternal(request, response, chain));

        // Known gap: no rollback of the "processing" placeholder on downstream failure.
        verify(store, never()).update(anyString(), any());
    }

    @Test
    void givenStoreThrowsOnUpdateAfterChainSucceedsWhenFilterThenExceptionPropagates() throws Exception {

        var body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var request = new MockHttpServletRequest("POST", "/v1/payments");
        request.addHeader(HEADER, KEY);
        request.setContent(body);
        var response = new MockHttpServletResponse();

        when(store.get(KEY)).thenReturn(Optional.empty());
        when(store.setIfAbsent(eq(KEY), any())).thenReturn(true);
        doAnswer(invocation -> {

            var chainResponse = (HttpServletResponse) invocation.getArgument(1);
            chainResponse.setStatus(201);
            chainResponse.getWriter().write("{}");

            return null;
        }).when(chain).doFilter(any(), any());
        doThrow(new IdempotencyStoreException("Failed to update idempotency key", new RuntimeException()))
            .when(store).update(eq(KEY), any());

        assertThrows(IdempotencyStoreException.class, () -> filter.doFilterInternal(request, response, chain));
    }

    @Test
    void givenIOExceptionWhileWritingErrorResponseWhenSendErrorThenRuntimeExceptionThrown() throws Exception {

        var request = new MockHttpServletRequest("POST", "/v1/payments");
        var response = mock(HttpServletResponse.class);

        when(response.getWriter()).thenThrow(new IOException("disk full"));

        var ex = assertThrows(RuntimeException.class, () -> filter.doFilterInternal(request, response, chain));

        assertEquals("Error while writing error to response", ex.getMessage());
        assertThat(ex.getCause()).isInstanceOf(IOException.class);
        verifyNoInteractions(chain, store);
    }
}
