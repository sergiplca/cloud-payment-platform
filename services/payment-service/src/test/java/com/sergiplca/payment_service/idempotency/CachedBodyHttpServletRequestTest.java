package com.sergiplca.payment_service.idempotency;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class CachedBodyHttpServletRequestTest {

    @Test
    void givenBodyBytesWhenInputStreamReadTwiceThenBothReadsReturnFullBody() throws Exception {

        byte[] body = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);
        var cachedRequest = new CachedBodyHttpServletRequest(new MockHttpServletRequest(), body);

        byte[] firstRead = cachedRequest.getInputStream().readAllBytes();
        byte[] secondRead = cachedRequest.getInputStream().readAllBytes();

        assertArrayEquals(body, firstRead);
        assertArrayEquals(body, secondRead);
    }
}
