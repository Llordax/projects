package com.bastion.auditoria.infrastructure.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.bastion.auditoria.infrastructure.persistence.entity.EventoAuditoriaJpaEntity;

public interface EventoAuditoriaSpringDataRepository
        extends JpaRepository<EventoAuditoriaJpaEntity, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO audit_event (
                event_id, event_type, schema_version, occurred_at, aggregate_id,
                correlation_id, data, topic, partition_id, record_offset
            ) VALUES (
                :eventId, :eventType, :schemaVersion, :occurredAt, :aggregateId,
                :correlationId, CAST(:data AS jsonb), :topic, :partitionId, :recordOffset
            ) ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int insertarSiNoExiste(
            @Param("eventId") UUID eventId,
            @Param("eventType") String eventType,
            @Param("schemaVersion") int schemaVersion,
            @Param("occurredAt") java.time.Instant occurredAt,
            @Param("aggregateId") String aggregateId,
            @Param("correlationId") UUID correlationId,
            @Param("data") String data,
            @Param("topic") String topic,
            @Param("partitionId") int partition,
            @Param("recordOffset") long offset);

    Optional<EventoAuditoriaJpaEntity> findByEventId(UUID eventId);

    List<EventoAuditoriaJpaEntity> findAllByAggregateIdOrderByOccurredAtAsc(String aggregateId);

    List<EventoAuditoriaJpaEntity> findAllByCorrelationIdOrderByOccurredAtAsc(UUID correlationId);
}
