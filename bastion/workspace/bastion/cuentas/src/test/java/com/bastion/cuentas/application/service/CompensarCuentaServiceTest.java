package com.bastion.cuentas.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.bastion.cuentas.application.port.out.CuentaRepository;
import com.bastion.cuentas.application.port.out.EventoOutboxPort;
import com.bastion.cuentas.application.port.out.MovimientoCuentaRepository;
import com.bastion.cuentas.domain.model.Cuenta;
import com.bastion.cuentas.domain.model.TipoMovimientoCuenta;
import com.bastion.eventos.contrato.Evento;

class CompensarCuentaServiceTest {
    @Test
    void repetirLaCompensacionNoAcreditaDosVeces() {
        CuentaRepository cuentaRepository = mock(CuentaRepository.class);
        EventoOutboxPort eventoOutboxPort = mock(EventoOutboxPort.class);
        MovimientoCuentaRepository movimientoRepository = mock(MovimientoCuentaRepository.class);
        UUID cuentaId = UUID.randomUUID();
        UUID transferenciaId = UUID.randomUUID();
        Cuenta cuenta = new Cuenta(cuentaId, UUID.randomUUID(), Currency.getInstance("EUR"));
        cuenta.acreditar(new BigDecimal("10.00"));
        cuenta.debitar(new BigDecimal("10.00"));

        when(movimientoRepository.existe(transferenciaId, TipoMovimientoCuenta.COMPENSACION))
                .thenReturn(false, true);
        when(movimientoRepository.registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.COMPENSACION)).thenReturn(true);
        when(cuentaRepository.buscarPorId(cuentaId)).thenReturn(Optional.of(cuenta));
        when(cuentaRepository.guardar(cuenta)).thenReturn(cuenta);

        CompensarCuentaService servicio = new CompensarCuentaService(
                cuentaRepository, eventoOutboxPort, movimientoRepository);

        servicio.ejecutar(cuentaId, transferenciaId, new BigDecimal("10.00"),
                Currency.getInstance("EUR"));
        servicio.ejecutar(cuentaId, transferenciaId, new BigDecimal("10.00"),
                Currency.getInstance("EUR"));

        assertThat(cuenta.saldo()).isEqualByComparingTo("10.00");
        verify(cuentaRepository).guardar(cuenta);
        verify(movimientoRepository).registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.COMPENSACION);
        verify(eventoOutboxPort).registrar(any(Evento.class));
        verify(eventoOutboxPort, never()).registrarRechazo(any(Evento.class));
    }
}
