package com.sergiplca.payment_service.configuration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static com.sergiplca.payment_service.configuration.CorrelationIdFilter.HEADER_NAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    @Test
    void givenRequestWithCorrelationIdHeaderWhenFilterThenSameIdIsEchoedOnResponse() throws Exception {

        when(request.getHeader(HEADER_NAME)).thenReturn("existing-correlation-id");

        filter.doFilterInternal(request, response, filterChain);

        verify(response).setHeader(HEADER_NAME, "existing-correlation-id");
        verify(filterChain).doFilter(request, response);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void givenNoOrBlankCorrelationIdHeaderWhenFilterThenNewIdIsGeneratedAndSetOnResponse(String header)
        throws Exception {

        when(request.getHeader(HEADER_NAME)).thenReturn(header);

        filter.doFilterInternal(request, response, filterChain);

        ArgumentCaptor<String> generatedId = ArgumentCaptor.forClass(String.class);
        verify(response).setHeader(eq(HEADER_NAME), generatedId.capture());
        assertThat(generatedId.getValue()).isNotBlank();
        verify(filterChain).doFilter(request, response);
    }
}