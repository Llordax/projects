package com.bastion.transferencias.application.service;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bastion.eventos.contrato.Evento;
import com.bastion.eventos.contrato.TiposEvento;
import com.bastion.eventos.contrato.cuentas.CompensacionSolicitadaData;
import com.bastion.transferencias.application.exception.TransferenciaNoEncontradaException;
import com.bastion.transferencias.application.port.in.ProcesarCreditoRechazadoUseCase;
import com.bastion.transferencias.application.port.out.EventoOutboxPort;
import com.bastion.transferencias.application.port.out.TransferenciaRepository;
import com.bastion.transferencias.domain.model.Transferencia;
import com.bastion.transferencias.domain.model.EstadoTransferencia;

@Service
public class ProcesarCreditoRechazadoService implements ProcesarCreditoRechazadoUseCase {

    private final TransferenciaRepository transferenciaRepository;
    private final EventoOutboxPort eventoOutboxPort;

    public ProcesarCreditoRechazadoService(
            TransferenciaRepository transferenciaRepository,
            EventoOutboxPort eventoOutboxPort) {
        this.transferenciaRepository = Objects.requireNonNull(
                transferenciaRepository,
                "transferenciaRepository no puede ser null"
        );
        this.eventoOutboxPort = Objects.requireNonNull(
                eventoOutboxPort,
                "eventoOutboxPort no puede ser null"
        );
    }

    @Override
    @Transactional
    public void ejecutar(
            UUID transferenciaId,
            String motivo,
            UUID correlationId
    ) {
        Objects.requireNonNull(transferenciaId, "transferenciaId no puede ser null");
        Objects.requireNonNull(correlationId, "correlationId no puede ser null");

        Transferencia transferencia = transferenciaRepository.buscarPorId(transferenciaId)
                .orElseThrow(() ->
                        new TransferenciaNoEncontradaException(transferenciaId));

        if (transferencia.estado() == EstadoTransferencia.PENDIENTE_COMPENSACION
                || transferencia.estado() == EstadoTransferencia.COMPENSADA
                || transferencia.estado() == EstadoTransferencia.ERROR_COMPENSACION) {
            return;
        }

        transferencia.registrarCreditoRechazado(motivo);
        Transferencia guardada = transferenciaRepository.guardar(transferencia);

        UUID eventId = UUID.randomUUID();
        Evento<CompensacionSolicitadaData> evento = new Evento<>(
                eventId,
                TiposEvento.COMPENSACION_SOLICITADA,
                1,
                Instant.now(),
                guardada.id().toString(),
                correlationId,
                new CompensacionSolicitadaData(
                        guardada.id(),
                        guardada.cuentaOrigenId(),
                        guardada.importe(),
                        guardada.moneda().getCurrencyCode(),
                        motivo
                )
        );

        eventoOutboxPort.registrar(evento);
    }
}
