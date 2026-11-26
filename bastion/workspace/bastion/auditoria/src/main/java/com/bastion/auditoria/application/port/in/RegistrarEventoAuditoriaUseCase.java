package com.bastion.auditoria.application.port.in;

import com.bastion.auditoria.domain.model.EventoAuditoria;

public interface RegistrarEventoAuditoriaUseCase {
    void ejecutar(EventoAuditoria evento);
}
