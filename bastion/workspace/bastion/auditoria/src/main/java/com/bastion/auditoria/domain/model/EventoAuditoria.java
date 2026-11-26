package com.bastion.auditoria.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;

public record EventoAuditoria(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String aggregateId,
        UUID correlationId,
        JsonNode data,
        String topic,
        int partition,
        long offset,
        Instant registradoAt
) {
    public EventoAuditoria {
        Objects.requireNonNull(eventId, "eventId no puede ser null");
        Objects.requireNonNull(eventType, "eventType no puede ser null");
        Objects.requireNonNull(occurredAt, "occurredAt no puede ser null");
        Objects.requireNonNull(aggregateId, "aggregateId no puede ser null");
        Objects.requireNonNull(correlationId, "correlationId no puede ser null");
        Objects.requireNonNull(data, "data no puede ser null");
        Objects.requireNonNull(topic, "topic no puede ser null");
        Objects.requireNonNull(registradoAt, "registradoAt no puede ser null");
    }
}
