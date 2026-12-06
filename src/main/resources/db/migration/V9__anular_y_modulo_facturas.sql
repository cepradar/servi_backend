-- Anulación lógica de ventas
ALTER TABLE venta ADD COLUMN IF NOT EXISTS activo BOOLEAN NOT NULL DEFAULT TRUE;

-- Metadatos de transmisión DIAN en el maestro de facturas
ALTER TABLE facturas ADD COLUMN IF NOT EXISTS xml_firmado TEXT;
ALTER TABLE facturas ADD COLUMN IF NOT EXISTS xml_firmado_ok BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE facturas ADD COLUMN IF NOT EXISTS mensaje_dian TEXT;
ALTER TABLE facturas ADD COLUMN IF NOT EXISTS track_id VARCHAR(80);
ALTER TABLE facturas ADD COLUMN IF NOT EXISTS fecha_envio_dian TIMESTAMP;

-- Bitácora de comunicación con la DIAN / proveedor tecnológico
CREATE TABLE IF NOT EXISTS factura_logs_dian (
    id                 BIGSERIAL PRIMARY KEY,
    factura_id         BIGINT NOT NULL REFERENCES facturas (id_factura),
    intentos           INT NOT NULL DEFAULT 1,
    peticion_enviada   TEXT,
    respuesta_recibida TEXT,
    resultado          VARCHAR(20),
    fecha_intento      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_factura_logs_dian_factura ON factura_logs_dian (factura_id);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_factura_logs_dian_factura') THEN
        ALTER TABLE factura_logs_dian
            ADD CONSTRAINT fk_factura_logs_dian_factura
            FOREIGN KEY (factura_id) REFERENCES facturas(id_factura);
    END IF;
END;
$$;
