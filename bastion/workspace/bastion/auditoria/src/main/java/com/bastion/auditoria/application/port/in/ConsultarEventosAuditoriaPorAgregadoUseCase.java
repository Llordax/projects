package com.bastion.auditoria.application.port.in;

import java.util.List;

import com.bastion.auditoria.domain.model.EventoAuditoria;

public interface ConsultarEventosAuditoriaPorAgregadoUseCase {
    List<EventoAuditoria> ejecutar(String aggregateId);
}
