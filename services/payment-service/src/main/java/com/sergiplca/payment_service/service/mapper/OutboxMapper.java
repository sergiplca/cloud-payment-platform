package com.sergiplca.payment_service.service.mapper;

import com.sergiplca.payment_service.configuration.MapStructConfig;
import com.sergiplca.payment_service.model.dto.OutboxEventResponseDto;
import com.sergiplca.payment_service.model.entity.OutboxEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = MapStructConfig.class)
public interface OutboxMapper {

    @Mapping(target = "ageInSeconds",
        expression = "java(java.time.Duration.between(outboxEvent.getCreationTimestamp(), java.time.Instant.now()).getSeconds())")
    OutboxEventResponseDto toResponse(OutboxEvent outboxEvent);
}
