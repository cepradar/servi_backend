CREATE TABLE IF NOT EXISTS pago_transaccion (
    id                  BIGSERIAL PRIMARY KEY,
    venta_id            VARCHAR(30)    NOT NULL,
    proveedor           VARCHAR(20)    NOT NULL,
    referencia_comercio VARCHAR(36)    NOT NULL,
    clave_idempotencia  VARCHAR(36)    NOT NULL,
    referencia_externa  VARCHAR(100),
    estado              VARCHAR(20)    NOT NULL,
    monto               NUMERIC(12, 2) NOT NULL,
    moneda              VARCHAR(3)     NOT NULL DEFAULT 'COP',
    telefono_ultimos4   VARCHAR(4),
    codigo_resultado    VARCHAR(60),
    requiere_revision   BOOLEAN        NOT NULL DEFAULT FALSE,
    intentos_consulta   INTEGER        NOT NULL DEFAULT 0,
    creado_en           TIMESTAMP      NOT NULL,
    actualizado_en      TIMESTAMP      NOT NULL,
    expira_en           TIMESTAMP,
    ultima_consulta_en  TIMESTAMP,
    resuelto_en         TIMESTAMP,
    CONSTRAINT fk_pago_transaccion_venta FOREIGN KEY (venta_id) REFERENCES venta (id),
    CONSTRAINT chk_pago_transaccion_estado CHECK (estado IN
        ('CREATING', 'PENDING', 'UNCERTAIN', 'APPROVED', 'REJECTED', 'EXPIRED', 'CANCELLED', 'FAILED')),
    CONSTRAINT chk_pago_transaccion_monto CHECK (monto > 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_pago_transaccion_referencia
    ON pago_transaccion (proveedor, referencia_comercio);

CREATE UNIQUE INDEX IF NOT EXISTS uq_pago_transaccion_idempotencia
    ON pago_transaccion (clave_idempotencia);

CREATE UNIQUE INDEX IF NOT EXISTS uq_pago_transaccion_externa
    ON pago_transaccion (proveedor, referencia_externa)
    WHERE referencia_externa IS NOT NULL;

-- Una venta solo puede tener un cobro en curso o aprobado a la vez.
CREATE UNIQUE INDEX IF NOT EXISTS uq_pago_transaccion_venta_activa
    ON pago_transaccion (venta_id)
    WHERE estado IN ('CREATING', 'PENDING', 'UNCERTAIN', 'APPROVED');

CREATE INDEX IF NOT EXISTS idx_pago_transaccion_venta
    ON pago_transaccion (venta_id, id DESC);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_pago_transaccion_venta') THEN
        ALTER TABLE pago_transaccion
            ADD CONSTRAINT fk_pago_transaccion_venta
            FOREIGN KEY (venta_id) REFERENCES venta(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_pago_transaccion_estado') THEN
        ALTER TABLE pago_transaccion
            ADD CONSTRAINT chk_pago_transaccion_estado
            CHECK (estado IN
                ('CREATING', 'PENDING', 'UNCERTAIN', 'APPROVED', 'REJECTED', 'EXPIRED', 'CANCELLED', 'FAILED'));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_pago_transaccion_monto') THEN
        ALTER TABLE pago_transaccion
            ADD CONSTRAINT chk_pago_transaccion_monto
            CHECK (monto > 0);
    END IF;
END;
$$;
