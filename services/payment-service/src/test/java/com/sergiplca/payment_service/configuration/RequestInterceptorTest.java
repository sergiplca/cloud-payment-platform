package com.sergiplca.payment_service.configuration;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestInterceptorTest {

    private final RequestInterceptor interceptor = new RequestInterceptor();

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Test
    void givenNormalRequestWhenPreHandleThenReturnsTrue() {

        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/v1/payments");

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
    }

    @Test
    void givenRequestThrowingWhenPreHandleThenReturnsFalse() {

        when(request.getMethod()).thenThrow(new RuntimeException("boom"));

        boolean result = interceptor.preHandle(request, response, new Object());

        assertThat(result).isFalse();
    }
}