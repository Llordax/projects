package com.bastion.auditoria.application.service;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.bastion.auditoria.application.port.in.ConsultarEventoAuditoriaUseCase;
import com.bastion.auditoria.application.port.out.EventoAuditoriaRepository;
import com.bastion.auditoria.domain.model.EventoAuditoria;

@Service
public class ConsultarEventoAuditoriaService implements ConsultarEventoAuditoriaUseCase {
    private final EventoAuditoriaRepository repository;

    public ConsultarEventoAuditoriaService(EventoAuditoriaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository no puede ser null");
    }

    @Override
    public Optional<EventoAuditoria> ejecutar(UUID eventId) {
        return repository.buscarPorId(Objects.requireNonNull(eventId, "eventId no puede ser null"));
    }
}
