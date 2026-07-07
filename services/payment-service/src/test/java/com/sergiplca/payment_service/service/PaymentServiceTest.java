package com.sergiplca.payment_service.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sergiplca.payment_service.client.OrderClient;
import com.sergiplca.payment_service.exception.NotFoundException;
import com.sergiplca.payment_service.model.dto.event.EventDto;
import com.sergiplca.payment_service.model.dto.event.PaymentEventDto;
import com.sergiplca.payment_service.model.entity.Payment;
import com.sergiplca.payment_service.model.enums.PaymentStatus;
import com.sergiplca.payment_service.repository.PaymentRepository;
import com.sergiplca.payment_service.service.mapper.PaymentMapper;
import com.sergiplca.payment_service.service.outbox.OutboxService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.math.BigDecimal;

import static com.sergiplca.payment_service.fixtures.OrderFixtures.getOrderResponseDto;
import static com.sergiplca.payment_service.fixtures.PaymentFixtures.*;
import static com.sergiplca.payment_service.model.enums.EventType.PAYMENT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentMapper paymentMapper;

    @Mock
    private OrderClient orderClient;

    @Mock
    private OutboxService outboxService;

    @Mock
    private Authentication authentication;

    @Mock
    private Jwt jwt;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {

        paymentService = new PaymentService(paymentRepository, paymentMapper, orderClient, outboxService, objectMapper);
    }

    @AfterEach
    void tearDown() {

        SecurityContextHolder.clearContext();
    }

    private void mockAuthenticatedUser(Long userId) {

        SecurityContext securityContext = mock(SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(jwt);
        when(jwt.getClaim("userId")).thenReturn(userId);
        SecurityContextHolder.setContext(securityContext);
    }

    @Test
    void givenPaymentRequestDtoWhenCreatePaymentThenPaymentIsCreated() throws JsonProcessingException {

        var paymentRequestDto = getPaymentRequestDto();
        var paymentEventDto = getPaymentEventDto(1L);
        var eventDto = new EventDto<PaymentEventDto>();
        eventDto.setPayload(paymentEventDto);

        var mappedPayment = getPayment(1L);
        mappedPayment.setStatus(null);
        var expectedResponse = getPaymentResponseDto(1L);

        mockAuthenticatedUser(42L);
        when(paymentMapper.toEntity(paymentRequestDto)).thenReturn(mappedPayment);
        when(paymentRepository.save(any())).thenReturn(getPayment(1L));
        when(orderClient.getOrder(1L)).thenReturn(ResponseEntity.ok(getOrderResponseDto(1L)));
        when(paymentMapper.toEventDto(any(Payment.class))).thenReturn(paymentEventDto);
        when(paymentMapper.toResponse(any(Payment.class))).thenReturn(expectedResponse);
        doNothing().when(outboxService).saveOutboxEvent(any(), any(), any());

        var result = paymentService.createPayment(paymentRequestDto);

        ArgumentCaptor<Payment> orderCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(orderCaptor.capture());
        assertEquals(BigDecimal.TEN, orderCaptor.getValue().getAmount());
        assertEquals("EUR", orderCaptor.getValue().getCurrency());
        assertEquals("abc", orderCaptor.getValue().getCustomerReference());
        assertEquals(PaymentStatus.CREATED, orderCaptor.getValue().getStatus());
        assertEquals(42L, orderCaptor.getValue().getUserId());
        assertEquals(expectedResponse, result);
        verify(outboxService).saveOutboxEvent(
            objectMapper.writeValueAsString(paymentEventDto), PAYMENT.getValue(), null);
    }

    @Test
    void givenPaymentRequestDtoForNonExistingOrderWhenCreatePaymentThenError() {

        var requestDto = getPaymentRequestDto();

        when(orderClient.getOrder(1L)).thenReturn(ResponseEntity.notFound().build());

        var ex = assertThrows(NotFoundException.class, () -> paymentService.createPayment(requestDto));
        assertEquals("Order with id " + requestDto.getOrderId() + " was not found", ex.getMessage());
    }
}
