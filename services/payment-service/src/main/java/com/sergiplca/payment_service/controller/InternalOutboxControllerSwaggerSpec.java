package com.sergiplca.payment_service.controller;

import com.sergiplca.payment_service.model.dto.OutboxEventResponseDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;

@Tag(name = "Internal Outbox", description = "Internal service-to-service endpoints for outbox inspection (requires ops:read scope)")
@SecurityRequirement(name = "bearerAuth")
public interface InternalOutboxControllerSwaggerSpec {

    @Operation(
        summary = "List stuck outbox events",
        description = "Returns outbox events older than minAgeInSeconds that have not yet been dispatched, excluding their payload"
    )
    @ApiResponses({
        @ApiResponse(
            responseCode = "200",
            description = "Stuck outbox events",
            content = @Content(mediaType = "application/json")
        ),
        @ApiResponse(
            responseCode = "400",
            description = "Invalid query parameters",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token",
            content = @Content
        ),
        @ApiResponse(
            responseCode = "403",
            description = "Token lacks the ops:read scope",
            content = @Content
        )
    })
    List<OutboxEventResponseDto> listStuckOutboxEvents(@PositiveOrZero int minAgeInSeconds, @Positive @Max(500) int limit);
}
