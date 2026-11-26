package com.bastion.auditoria.infrastructure.adapter.in.kafka;

import java.io.IOException;
import java.time.Instant;
import java.util.Objects;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.bastion.auditoria.application.port.in.RegistrarEventoAuditoriaUseCase;
import com.bastion.auditoria.domain.model.EventoAuditoria;
import com.bastion.eventos.contrato.Evento;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class EventoAuditoriaKafkaListener {
    private static final TypeReference<Evento<JsonNode>> TIPO_EVENTO = new TypeReference<>() { };

    private final ObjectMapper objectMapper;
    private final RegistrarEventoAuditoriaUseCase registrarEvento;

    public EventoAuditoriaKafkaListener(
            ObjectMapper objectMapper,
            RegistrarEventoAuditoriaUseCase registrarEvento) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper no puede ser null");
        this.registrarEvento = Objects.requireNonNull(registrarEvento, "registrarEvento no puede ser null");
    }

    @KafkaListener(
            topics = {"bastion.cuenta", "bastion.cuenta.v1", "bastion.transferencia.v1", "bastion.antifraude.v1"},
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void consumir(ConsumerRecord<String, String> mensaje) throws IOException {
        JsonNode contenido = objectMapper.readTree(mensaje.value());
        if (contenido != null && contenido.isTextual()) {
            contenido = objectMapper.readTree(contenido.textValue());
        }

        Evento<JsonNode> evento = objectMapper.readValue(contenido.traverse(objectMapper), TIPO_EVENTO);
        registrarEvento.ejecutar(new EventoAuditoria(
                evento.eventId(),
                evento.eventType(),
                evento.schemaVersion(),
                evento.occurredAt(),
                evento.aggregateId(),
                evento.correlationId(),
                evento.data(),
                mensaje.topic(),
                mensaje.partition(),
                mensaje.offset(),
                Instant.now()
        ));
    }
}
