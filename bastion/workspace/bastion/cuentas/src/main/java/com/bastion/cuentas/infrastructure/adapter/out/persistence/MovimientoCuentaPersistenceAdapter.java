package com.bastion.cuentas.infrastructure.adapter.out.persistence;

import java.util.Objects;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.bastion.cuentas.application.port.out.MovimientoCuentaRepository;
import com.bastion.cuentas.domain.model.TipoMovimientoCuenta;

@Repository
public class MovimientoCuentaPersistenceAdapter implements MovimientoCuentaRepository {
    private static final String EXISTE_SQL = """
            SELECT EXISTS (
                SELECT 1
                FROM idempotencia_movimiento_cuenta
                WHERE transferencia_id = ? AND tipo = ?
            )
            """;

    private static final String REGISTRAR_SQL = """
            INSERT INTO idempotencia_movimiento_cuenta (transferencia_id, cuenta_id, tipo)
            VALUES (?, ?, ?)
            ON CONFLICT (transferencia_id, tipo) DO NOTHING
            """;

    private final JdbcTemplate jdbcTemplate;

    public MovimientoCuentaPersistenceAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = Objects.requireNonNull(jdbcTemplate, "jdbcTemplate no puede ser null");
    }

    @Override
    public boolean existe(UUID transferenciaId, TipoMovimientoCuenta tipo) {
        Boolean existe = jdbcTemplate.queryForObject(
                EXISTE_SQL,
                Boolean.class,
                transferenciaId,
                tipo.name()
        );
        return Boolean.TRUE.equals(existe);
    }

    @Override
    public boolean registrarSiNoExiste(
            UUID transferenciaId,
            UUID cuentaId,
            TipoMovimientoCuenta tipo
    ) {
        return jdbcTemplate.update(
                REGISTRAR_SQL,
                transferenciaId,
                cuentaId,
                tipo.name()
        ) == 1;
    }
}
