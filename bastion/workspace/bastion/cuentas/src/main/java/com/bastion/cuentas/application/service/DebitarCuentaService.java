package com.bastion.cuentas.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.Currency;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bastion.cuentas.application.exception.CuentaNoEncontradaException;
import com.bastion.cuentas.application.port.in.DebitarCuentaUseCase;
import com.bastion.cuentas.application.port.out.CuentaRepository;
import com.bastion.cuentas.application.port.out.EventoOutboxPort;
import com.bastion.cuentas.application.port.out.MovimientoCuentaRepository;
import com.bastion.cuentas.domain.model.Cuenta;
import com.bastion.cuentas.domain.model.ReglaCuentaException;
import com.bastion.cuentas.domain.model.TipoMovimientoCuenta;
import com.bastion.eventos.contrato.Evento;
import com.bastion.eventos.contrato.TiposEvento;
import com.bastion.eventos.contrato.cuentas.DebitoRealizadoData;
import com.bastion.eventos.contrato.cuentas.DebitoRechazadoData;

@Service
public class DebitarCuentaService implements DebitarCuentaUseCase {

    private final CuentaRepository cuentaRepository;
    private final EventoOutboxPort eventoOutboxPort;
    private final MovimientoCuentaRepository movimientoCuentaRepository;

    public DebitarCuentaService(
            CuentaRepository cuentaRepository,
            EventoOutboxPort eventoOutboxPort,
            MovimientoCuentaRepository movimientoCuentaRepository) {
        this.cuentaRepository = Objects.requireNonNull(
                cuentaRepository,
                "cuentaRepository no puede ser null"
        );
        this.eventoOutboxPort = Objects.requireNonNull(
                eventoOutboxPort,
                "eventoOutboxPort no puede ser null"
        );
        this.movimientoCuentaRepository = Objects.requireNonNull(
                movimientoCuentaRepository,
                "movimientoCuentaRepository no puede ser null"
        );
    }

    @Override
    @Transactional
    public Cuenta ejecutar(UUID cuentaId, UUID transferenciaId, BigDecimal importe, Currency moneda) {
        Objects.requireNonNull(cuentaId, "cuentaId no puede ser null");
        Objects.requireNonNull(transferenciaId, "transferenciaId no puede ser null");

        if (movimientoCuentaRepository.existe(transferenciaId, TipoMovimientoCuenta.DEBITO)) {
            return cuentaRepository.buscarPorId(cuentaId)
                    .orElseThrow(() -> new CuentaNoEncontradaException(cuentaId));
        }

        Cuenta cuenta;

        try {
            cuenta = cuentaRepository.buscarPorId(cuentaId)
                    .orElseThrow(() -> new CuentaNoEncontradaException(cuentaId));
        } catch (CuentaNoEncontradaException excepcion) {
            registrarDebitoRechazado(
                    cuentaId,
                    transferenciaId,
                    excepcion.getMessage()
            );
            throw excepcion;
        }

        try {
            if (moneda != null) {
                cuenta.validarMoneda(moneda);
            }
            cuenta.validarDebito(importe);
        } catch (ReglaCuentaException excepcion) {
            registrarDebitoRechazado(
                    cuenta.id(),
                    transferenciaId,
                    excepcion.getMessage() != null
                            ? excepcion.getMessage()
                            : excepcion.codigo().name()
            );
            throw excepcion;
        }

        if (!movimientoCuentaRepository.registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.DEBITO)) {
            return cuentaRepository.buscarPorId(cuentaId).orElse(cuenta);
        }

        cuenta.debitar(importe);

        Cuenta cuentaGuardada = cuentaRepository.guardar(cuenta);
        UUID eventId = UUID.randomUUID();

        Evento<DebitoRealizadoData> evento = new Evento<>(
                eventId,
                TiposEvento.DEBITO_REALIZADO,
                1,
                Instant.now(),
                cuentaGuardada.id().toString(),
                transferenciaId,
                new DebitoRealizadoData(
                        transferenciaId,
                        cuentaGuardada.id(),
                        importe,
                        cuentaGuardada.saldo(),
                        cuentaGuardada.moneda().getCurrencyCode()
                )
        );

        eventoOutboxPort.registrar(evento);
        return cuentaGuardada;
    }

    private void registrarDebitoRechazado(
            UUID cuentaId,
            UUID transferenciaId,
            String motivo
    ) {
        UUID eventId = UUID.randomUUID();
        Evento<DebitoRechazadoData> evento = new Evento<>(
                eventId,
                TiposEvento.DEBITO_RECHAZADO,
                1,
                Instant.now(),
                cuentaId.toString(),
                transferenciaId,
                new DebitoRechazadoData(
                        transferenciaId,
                        cuentaId,
                        motivo
                )
        );

        eventoOutboxPort.registrarRechazo(evento);
    }
}
