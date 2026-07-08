package com.sergiplca.payment_service.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.Instant;

@Data
@Schema(description = "Outbox event awaiting dispatch, excluding its payload")
public class OutboxEventResponseDto {

    @Schema(example = "123", description = "Outbox event identifier")
    private Long id;

    @Schema(example = "PAYMENT_CREATED", description = "Event type")
    private String eventType;

    @Schema(example = "payments.payment.created", description = "Kafka topic the event will be published to")
    private String destinationTopic;

    @Schema(description = "Timestamp the event was written to the outbox")
    private Instant creationTimestamp;

    @Schema(example = "342", description = "Seconds elapsed since the event was created")
    private Long ageInSeconds;
}
