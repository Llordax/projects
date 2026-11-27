CREATE TABLE idempotencia_movimiento_cuenta (
    transferencia_id UUID NOT NULL,
    cuenta_id UUID NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    registrado_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_idempotencia_movimiento_cuenta
        PRIMARY KEY (transferencia_id, tipo),
    CONSTRAINT ck_idempotencia_movimiento_tipo
        CHECK (tipo IN ('DEBITO', 'CREDITO', 'COMPENSACION'))
);

CREATE INDEX ix_idempotencia_movimiento_cuenta_cuenta_id
    ON idempotencia_movimiento_cuenta (cuenta_id);
