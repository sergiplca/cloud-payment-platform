package com.sergiplca.payment_service.repository;

import com.sergiplca.payment_service.model.entity.OutboxEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findByCreationTimestampBefore(Instant cutoff, Pageable pageable);
}
