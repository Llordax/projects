package com.bastion.auditoria.infrastructure.adapter.in.rest;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.bastion.auditoria.application.port.in.ConsultarEventoAuditoriaUseCase;
import com.bastion.auditoria.application.port.in.ConsultarEventosAuditoriaPorAgregadoUseCase;
import com.bastion.auditoria.application.port.in.ConsultarEventosAuditoriaPorCorrelacionUseCase;
import com.bastion.auditoria.domain.model.EventoAuditoria;

@RestController
@RequestMapping("/api/v1/auditoria/eventos")
public class EventoAuditoriaController {
    private final ConsultarEventoAuditoriaUseCase consultarPorId;
    private final ConsultarEventosAuditoriaPorAgregadoUseCase consultarPorAgregado;
    private final ConsultarEventosAuditoriaPorCorrelacionUseCase consultarPorCorrelacion;

    public EventoAuditoriaController(
            ConsultarEventoAuditoriaUseCase consultarPorId,
            ConsultarEventosAuditoriaPorAgregadoUseCase consultarPorAgregado,
            ConsultarEventosAuditoriaPorCorrelacionUseCase consultarPorCorrelacion) {
        this.consultarPorId = consultarPorId;
        this.consultarPorAgregado = consultarPorAgregado;
        this.consultarPorCorrelacion = consultarPorCorrelacion;
    }

    @GetMapping("/{eventId}")
    public EventoAuditoria buscarPorId(@PathVariable("eventId") UUID eventId) {
        return consultarPorId.ejecutar(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No existe el evento de auditoría " + eventId));
    }

    @GetMapping
    public List<EventoAuditoria> buscarPorAgregado(@RequestParam("aggregateId") String aggregateId) {
        return consultarPorAgregado.ejecutar(aggregateId);
    }

    @GetMapping("/correlacion/{correlationId}")
    public List<EventoAuditoria> buscarPorCorrelacion(@PathVariable("correlationId") UUID correlationId) {
        return consultarPorCorrelacion.ejecutar(correlationId);
    }
}
