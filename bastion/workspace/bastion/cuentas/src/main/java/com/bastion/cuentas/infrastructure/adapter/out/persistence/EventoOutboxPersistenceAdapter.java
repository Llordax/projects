package com.bastion.cuentas.infrastructure.adapter.out.persistence;

import java.util.Objects;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.bastion.cuentas.application.port.out.EventoOutboxPort;
import com.bastion.cuentas.infrastructure.persistence.entity.OutboxJpaEntity;
import com.bastion.cuentas.infrastructure.persistence.repository.OutboxSpringDataRepository;
import com.bastion.eventos.contrato.Evento;
import com.fasterxml.jackson.databind.ObjectMapper;

@Repository
public class EventoOutboxPersistenceAdapter implements EventoOutboxPort {

    private final OutboxSpringDataRepository outboxSpringDataRepository;
    private final ObjectMapper objectMapper;

    public EventoOutboxPersistenceAdapter(
            OutboxSpringDataRepository outboxSpringDataRepository,
            ObjectMapper objectMapper
    ) {
        this.outboxSpringDataRepository = Objects.requireNonNull(
                outboxSpringDataRepository,
                "outboxSpringDataRepository no puede ser null"
        );
        this.objectMapper = Objects.requireNonNull(
                objectMapper,
                "objectMapper no puede ser null"
        );
    }

    @Override
    @Transactional
    public void registrar(Evento<?> evento) {
        guardarEvento(evento);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarRechazo(Evento<?> evento) {
        guardarEvento(evento);
    }

    private void guardarEvento(Evento<?> evento) {
        Objects.requireNonNull(evento, "evento no puede ser null");

        var payload = objectMapper.valueToTree(evento);

        OutboxJpaEntity entidad = new OutboxJpaEntity(
                evento.eventId(),
                "cuenta",
                evento.aggregateId(),
                evento.eventType(),
                payload,
                traceparentActual()
        );

        outboxSpringDataRepository.save(entidad);
    }

    private String traceparentActual() {
        SpanContext contexto = Span.current().getSpanContext();
        if (!contexto.isValid()) {
            return null;
        }

        return "00-%s-%s-%s".formatted(
                contexto.getTraceId(),
                contexto.getSpanId(),
                contexto.getTraceFlags().asHex()
        );
    }
}
