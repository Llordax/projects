package com.bastion.cuentas.application.port.out;

import java.util.UUID;

import com.bastion.cuentas.domain.model.TipoMovimientoCuenta;

public interface MovimientoCuentaRepository {
    boolean existe(UUID transferenciaId, TipoMovimientoCuenta tipo);

    boolean registrarSiNoExiste(
            UUID transferenciaId,
            UUID cuentaId,
            TipoMovimientoCuenta tipo
    );
}
