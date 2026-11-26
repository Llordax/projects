package com.bastion.auditoria.application.service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.bastion.auditoria.application.port.in.ConsultarEventosAuditoriaPorAgregadoUseCase;
import com.bastion.auditoria.application.port.out.EventoAuditoriaRepository;
import com.bastion.auditoria.domain.model.EventoAuditoria;

@Service
public class ConsultarEventosAuditoriaPorAgregadoService
        implements ConsultarEventosAuditoriaPorAgregadoUseCase {
    private final EventoAuditoriaRepository repository;

    public ConsultarEventosAuditoriaPorAgregadoService(EventoAuditoriaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository no puede ser null");
    }

    @Override
    public List<EventoAuditoria> ejecutar(String aggregateId) {
        if (aggregateId == null || aggregateId.isBlank()) {
            throw new IllegalArgumentException("aggregateId no puede estar vacío");
        }
        return repository.buscarPorAggregateId(aggregateId.trim());
    }
}
