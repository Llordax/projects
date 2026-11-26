package com.bastion.auditoria.application.port.in;

import java.util.List;
import java.util.UUID;

import com.bastion.auditoria.domain.model.EventoAuditoria;

public interface ConsultarEventosAuditoriaPorCorrelacionUseCase {
    List<EventoAuditoria> ejecutar(UUID correlationId);
}
