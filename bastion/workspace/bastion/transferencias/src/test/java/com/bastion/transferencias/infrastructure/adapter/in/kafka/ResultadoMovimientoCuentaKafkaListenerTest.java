package com.bastion.transferencias.infrastructure.adapter.in.kafka;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.bastion.transferencias.application.port.in.ProcesarCompensacionRealizadaUseCase;
import com.bastion.transferencias.application.port.in.ProcesarCompensacionRechazadaUseCase;
import com.bastion.transferencias.application.port.in.ProcesarCreditoRealizadoUseCase;
import com.bastion.transferencias.application.port.in.ProcesarCreditoRechazadoUseCase;
import com.bastion.transferencias.application.port.in.ProcesarDebitoRealizadoUseCase;
import com.bastion.transferencias.application.port.in.ProcesarDebitoRechazadoUseCase;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

class ResultadoMovimientoCuentaKafkaListenerTest {

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @Test
    void consumeEventoDebitoEnJsonEscapado() throws Exception {
        UUID transferenciaId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProcesarDebitoRealizadoUseCase procesarDebito = mock(
                ProcesarDebitoRealizadoUseCase.class
        );
        ResultadoMovimientoCuentaKafkaListener listener = nuevoListener(procesarDebito);

        String eventoJson = eventoDebito(transferenciaId, correlationId);
        String mensajeEscapado = objectMapper.writeValueAsString(eventoJson);

        listener.consumir(mensajeEscapado);

        verify(procesarDebito).ejecutar(transferenciaId, correlationId);
    }

    @Test
    void consumeEventoDebitoEnJsonNormal() throws Exception {
        UUID transferenciaId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProcesarDebitoRealizadoUseCase procesarDebito = mock(
                ProcesarDebitoRealizadoUseCase.class
        );
        ResultadoMovimientoCuentaKafkaListener listener = nuevoListener(procesarDebito);

        listener.consumir(eventoDebito(transferenciaId, correlationId));

        verify(procesarDebito).ejecutar(transferenciaId, correlationId);
    }

    private ResultadoMovimientoCuentaKafkaListener nuevoListener(
            ProcesarDebitoRealizadoUseCase procesarDebito) {
        return new ResultadoMovimientoCuentaKafkaListener(
                objectMapper,
                procesarDebito,
                mock(ProcesarDebitoRechazadoUseCase.class),
                mock(ProcesarCreditoRealizadoUseCase.class),
                mock(ProcesarCreditoRechazadoUseCase.class),
                mock(ProcesarCompensacionRealizadaUseCase.class),
                mock(ProcesarCompensacionRechazadaUseCase.class)
        );
    }

    private String eventoDebito(UUID transferenciaId, UUID correlationId) {
        return """
                {
                  "eventId": "%s",
                  "eventType": "debito.realizado",
                  "schemaVersion": 1,
                  "occurredAt": "2026-11-26T21:00:00Z",
                  "aggregateId": "%s",
                  "correlationId": "%s",
                  "data": {
                    "transferenciaId": "%s",
                    "cuentaId": "%s",
                    "importe": 10.00,
                    "saldoResultante": 90.00,
                    "moneda": "EUR"
                  }
                }
                """.formatted(
                UUID.randomUUID(),
                transferenciaId,
                correlationId,
                transferenciaId,
                UUID.randomUUID()
        );
    }
}
