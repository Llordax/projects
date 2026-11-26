package com.bastion.auditoria.application.service;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bastion.auditoria.application.port.in.RegistrarEventoAuditoriaUseCase;
import com.bastion.auditoria.application.port.out.EventoAuditoriaRepository;
import com.bastion.auditoria.domain.model.EventoAuditoria;

@Service
public class RegistrarEventoAuditoriaService implements RegistrarEventoAuditoriaUseCase {
    private final EventoAuditoriaRepository repository;

    public RegistrarEventoAuditoriaService(EventoAuditoriaRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository no puede ser null");
    }

    @Override
    @Transactional
    public void ejecutar(EventoAuditoria evento) {
        repository.guardarSiNoExiste(Objects.requireNonNull(evento, "evento no puede ser null"));
    }
}
