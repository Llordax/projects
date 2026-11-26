package com.bastion.auditoria.application.port.in;

import java.util.Optional;
import java.util.UUID;

import com.bastion.auditoria.domain.model.EventoAuditoria;

public interface ConsultarEventoAuditoriaUseCase {
    Optional<EventoAuditoria> ejecutar(UUID eventId);
}
