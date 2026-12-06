DO $$
DECLARE constraint_name TEXT;
BEGIN
    FOR constraint_name IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = 'facturas'::regclass
          AND contype = 'u'
          AND ((pg_get_constraintdef(oid) LIKE 'UNIQUE (prefijo, numero)%')
            OR (pg_get_constraintdef(oid) LIKE 'UNIQUE (consecutivo_dian)%'))
    LOOP
        EXECUTE format('ALTER TABLE facturas DROP CONSTRAINT %I', constraint_name);
    END LOOP;
END;
$$;

DROP INDEX IF EXISTS uq_factura_prefijo_numero;

CREATE UNIQUE INDEX IF NOT EXISTS uq_factura_envase_prefijo_numero
    ON facturas(envase_facturacion_id, prefijo, numero)
    WHERE envase_facturacion_id IS NOT NULL;
