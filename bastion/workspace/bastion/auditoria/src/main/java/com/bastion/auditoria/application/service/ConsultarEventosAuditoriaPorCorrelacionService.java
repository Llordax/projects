package com.bastion.auditoria.application.service;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.bastion.auditoria.application.port.in.ConsultarEventosAuditoriaPorCorrelacionUseCase;
import com.bastion.auditoria.application.port.out.EventoAuditoriaRepository;
import com.bastion.auditoria.domain.model.EventoAuditoria;

@Service
public class ConsultarEventosAuditoriaPorCorrelacionService
        implements ConsultarEventosAuditoriaPorCorrelacionUseCase {
    private final EventoAuditoriaRepository repository;

    public ConsultarEventosAuditoriaPorCorrelacionService(EventoAuditoriaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository no puede ser null");
    }

    @Override
    public List<EventoAuditoria> ejecutar(UUID correlationId) {
        return repository.buscarPorCorrelationId(
                Objects.requireNonNull(correlationId, "correlationId no puede ser null"));
    }
}
