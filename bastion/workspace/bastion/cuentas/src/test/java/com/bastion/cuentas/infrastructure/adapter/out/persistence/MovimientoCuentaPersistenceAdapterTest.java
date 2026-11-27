package com.bastion.cuentas.infrastructure.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.bastion.cuentas.domain.model.TipoMovimientoCuenta;

@Testcontainers(disabledWithoutDocker = true)
class MovimientoCuentaPersistenceAdapterTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    private static MovimientoCuentaPersistenceAdapter adapter;

    @BeforeAll
    static void prepararBaseDeDatos() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("""
                CREATE TABLE idempotencia_movimiento_cuenta (
                    transferencia_id UUID NOT NULL,
                    cuenta_id UUID NOT NULL,
                    tipo VARCHAR(20) NOT NULL,
                    registrado_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    PRIMARY KEY (transferencia_id, tipo)
                )
                """);
        adapter = new MovimientoCuentaPersistenceAdapter(jdbcTemplate);
    }

    @Test
    void claveUnicaImpideRegistrarDosVecesElMismoMovimiento() {
        UUID transferenciaId = UUID.randomUUID();
        UUID cuentaId = UUID.randomUUID();

        assertThat(adapter.registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.DEBITO)).isTrue();
        assertThat(adapter.registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.DEBITO)).isFalse();
        assertThat(adapter.existe(transferenciaId, TipoMovimientoCuenta.DEBITO)).isTrue();
    }

    @Test
    void unaTransferenciaAdmiteTiposDeMovimientoDistintos() {
        UUID transferenciaId = UUID.randomUUID();
        UUID cuentaId = UUID.randomUUID();

        assertThat(adapter.registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.DEBITO)).isTrue();
        assertThat(adapter.registrarSiNoExiste(
                transferenciaId, cuentaId, TipoMovimientoCuenta.COMPENSACION)).isTrue();
    }
}
