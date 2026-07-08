package com.sergiplca.payment_service.controller;

import com.sergiplca.payment_service.model.dto.OutboxEventResponseDto;
import com.sergiplca.payment_service.service.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/internal/outbox")
@RequiredArgsConstructor
@Validated
public class InternalOutboxController implements InternalOutboxControllerSwaggerSpec {

    private final OutboxService outboxService;

    @Override
    @GetMapping("/stuck")
    public List<OutboxEventResponseDto> listStuckOutboxEvents(
        @RequestParam int minAgeInSeconds,
        @RequestParam(defaultValue = "50") int limit) {

        return outboxService.listStuckOutboxEvents(minAgeInSeconds, limit);
    }
}
