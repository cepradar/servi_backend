ALTER TABLE pago_transaccion
    ALTER COLUMN venta_id DROP NOT NULL;

ALTER TABLE pago_transaccion
    ADD COLUMN IF NOT EXISTS orden_de_servicio_id VARCHAR(25);

ALTER TABLE orden_de_servicio
    ADD COLUMN IF NOT EXISTS forma_pago VARCHAR(30),
    ADD COLUMN IF NOT EXISTS pago_confirmado BOOLEAN DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS fecha_pago_confirmado TIMESTAMP;

UPDATE orden_de_servicio
SET pago_confirmado = FALSE
WHERE pago_confirmado IS NULL;

ALTER TABLE orden_de_servicio
    ALTER COLUMN pago_confirmado SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_pago_transaccion_orden') THEN
        ALTER TABLE pago_transaccion
            ADD CONSTRAINT fk_pago_transaccion_orden
            FOREIGN KEY (orden_de_servicio_id) REFERENCES orden_de_servicio (id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_pago_transaccion_origen') THEN
        ALTER TABLE pago_transaccion
            ADD CONSTRAINT chk_pago_transaccion_origen
            CHECK ((venta_id IS NOT NULL AND orden_de_servicio_id IS NULL)
                OR (venta_id IS NULL AND orden_de_servicio_id IS NOT NULL));
    END IF;
END;
$$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_pago_transaccion_orden_activa
    ON pago_transaccion (orden_de_servicio_id)
    WHERE orden_de_servicio_id IS NOT NULL
      AND estado IN ('CREATING', 'PENDING', 'UNCERTAIN', 'APPROVED');

CREATE INDEX IF NOT EXISTS idx_pago_transaccion_orden
    ON pago_transaccion (orden_de_servicio_id, id DESC);
