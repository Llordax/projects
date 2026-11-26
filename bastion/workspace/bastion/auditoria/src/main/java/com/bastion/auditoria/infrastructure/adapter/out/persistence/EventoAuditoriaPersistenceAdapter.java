package com.bastion.auditoria.infrastructure.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import com.bastion.auditoria.application.port.out.EventoAuditoriaRepository;
import com.bastion.auditoria.domain.model.EventoAuditoria;
import com.bastion.auditoria.infrastructure.persistence.entity.EventoAuditoriaJpaEntity;
import com.bastion.auditoria.infrastructure.persistence.repository.EventoAuditoriaSpringDataRepository;

@Repository
public class EventoAuditoriaPersistenceAdapter implements EventoAuditoriaRepository {
    private final EventoAuditoriaSpringDataRepository repository;

    public EventoAuditoriaPersistenceAdapter(EventoAuditoriaSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    public void guardarSiNoExiste(EventoAuditoria evento) {
        repository.insertarSiNoExiste(
                evento.eventId(), evento.eventType(), evento.schemaVersion(), evento.occurredAt(),
                evento.aggregateId(), evento.correlationId(), evento.data().toString(),
                evento.topic(), evento.partition(), evento.offset());
    }

    @Override
    public Optional<EventoAuditoria> buscarPorId(UUID eventId) {
        return repository.findByEventId(eventId).map(this::aModelo);
    }

    @Override
    public List<EventoAuditoria> buscarPorAggregateId(String aggregateId) {
        return repository.findAllByAggregateIdOrderByOccurredAtAsc(aggregateId).stream()
                .map(this::aModelo)
                .toList();
    }

    @Override
    public List<EventoAuditoria> buscarPorCorrelationId(UUID correlationId) {
        return repository.findAllByCorrelationIdOrderByOccurredAtAsc(correlationId).stream()
                .map(this::aModelo)
                .toList();
    }

    private EventoAuditoria aModelo(EventoAuditoriaJpaEntity entity) {
        return new EventoAuditoria(
                entity.getEventId(), entity.getEventType(), entity.getSchemaVersion(),
                entity.getOccurredAt(), entity.getAggregateId(), entity.getCorrelationId(),
                entity.getData(), entity.getTopic(), entity.getPartition(), entity.getOffset(),
                entity.getRegistradoAt());
    }
}
