package com.bastion.auditoria.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.bastion.auditoria.domain.model.EventoAuditoria;

public interface EventoAuditoriaRepository {
    void guardarSiNoExiste(EventoAuditoria evento);
    Optional<EventoAuditoria> buscarPorId(UUID eventId);
    List<EventoAuditoria> buscarPorAggregateId(String aggregateId);
    List<EventoAuditoria> buscarPorCorrelationId(UUID correlationId);
}
