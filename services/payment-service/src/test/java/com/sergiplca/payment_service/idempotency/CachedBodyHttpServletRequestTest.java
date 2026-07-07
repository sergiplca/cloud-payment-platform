package com.sergiplca.payment_service.idempotency;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachedBodyHttpServletRequestTest {

    private static final byte[] BODY = "{\"amount\":10}".getBytes(StandardCharsets.UTF_8);

    @Test
    void givenBodyBytesWhenInputStreamReadTwiceThenBothReadsReturnFullBody() throws Exception {

        var cachedRequest = new CachedBodyHttpServletRequest(new MockHttpServletRequest(), BODY);

        byte[] firstRead = cachedRequest.getInputStream().readAllBytes();
        byte[] secondRead = cachedRequest.getInputStream().readAllBytes();

        assertArrayEquals(BODY, firstRead);
        assertArrayEquals(BODY, secondRead);
    }

    @Test
    void givenBodyBytesWhenIsFinishedCheckedBeforeAndAfterConsumingThenReflectsStreamState() throws Exception {

        var cachedRequest = new CachedBodyHttpServletRequest(new MockHttpServletRequest(), BODY);
        var inputStream = cachedRequest.getInputStream();

        assertFalse(inputStream.isFinished());
        inputStream.readAllBytes();
        assertTrue(inputStream.isFinished());
    }

    @Test
    void givenCachedRequestWhenIsReadyThenAlwaysTrue() throws Exception {

        var cachedRequest = new CachedBodyHttpServletRequest(new MockHttpServletRequest(), BODY);

        assertTrue(cachedRequest.getInputStream().isReady());
    }

    @Test
    void givenRequestWithoutExplicitEncodingWhenGetReaderThenDefaultsToUtf8() throws Exception {

        var cachedRequest = new CachedBodyHttpServletRequest(new MockHttpServletRequest(), BODY);

        assertEquals("{\"amount\":10}", cachedRequest.getReader().readLine());
    }

    @Test
    void givenRequestWithExplicitEncodingWhenGetReaderThenBodyDecodedUsingIt() throws Exception {

        var request = new MockHttpServletRequest();
        request.setCharacterEncoding("UTF-8");
        var cachedRequest = new CachedBodyHttpServletRequest(request, BODY);

        assertEquals("{\"amount\":10}", cachedRequest.getReader().readLine());
    }
}
