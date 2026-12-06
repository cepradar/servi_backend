ALTER TABLE envases_facturacion
    ADD COLUMN IF NOT EXISTS clave_tecnica VARCHAR(200),
    ADD COLUMN IF NOT EXISTS vigencia_desde DATE,
    ADD COLUMN IF NOT EXISTS vigencia_hasta DATE,
    ADD COLUMN IF NOT EXISTS ambiente VARCHAR(20) NOT NULL DEFAULT 'PRUEBAS';

UPDATE envases_facturacion
SET responsabilidad_fiscal = 'R-99-PN'
WHERE responsabilidad_fiscal IS NULL
   OR responsabilidad_fiscal NOT IN ('R-99-PN', 'O-48');

UPDATE envases_facturacion
SET vigencia_desde = COALESCE(vigencia_desde, resolucion_fecha),
    vigencia_hasta = COALESCE(vigencia_hasta,
        CASE WHEN resolucion_fecha IS NOT NULL AND vigencia_meses IS NOT NULL
             THEN resolucion_fecha + (vigencia_meses || ' months')::interval ELSE NULL END::date);

UPDATE envases_facturacion
SET habilitado = FALSE
WHERE resolucion_numero IS NULL OR TRIM(resolucion_numero) = ''
   OR resolucion_fecha IS NULL
   OR vigencia_desde IS NULL OR vigencia_hasta IS NULL
   OR clave_tecnica IS NULL OR TRIM(clave_tecnica) = '';

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='chk_envase_responsabilidad_fiscal') THEN
        ALTER TABLE envases_facturacion ADD CONSTRAINT chk_envase_responsabilidad_fiscal
        CHECK (responsabilidad_fiscal IN ('R-99-PN','O-48'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='chk_envase_ambiente') THEN
        ALTER TABLE envases_facturacion ADD CONSTRAINT chk_envase_ambiente
        CHECK (ambiente IN ('PRUEBAS','PRODUCCION'));
    END IF;
END $$;

ALTER TABLE servicio
    ADD COLUMN IF NOT EXISTS impuesto NUMERIC(5,2) NOT NULL DEFAULT 0;

ALTER TABLE venta
    ADD COLUMN IF NOT EXISTS estado_facturacion VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE_FE',
    ADD COLUMN IF NOT EXISTS motivo_error_dian TEXT;

ALTER TABLE orden_de_servicio
    ADD COLUMN IF NOT EXISTS estado_facturacion VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE_FE',
    ADD COLUMN IF NOT EXISTS motivo_error_dian TEXT;

UPDATE venta v
SET estado_facturacion = 'FACTURADA_FE'
WHERE EXISTS (SELECT 1 FROM factura_detalles_origen fdo WHERE fdo.venta_id = v.id);

UPDATE orden_de_servicio o
SET estado_facturacion = 'FACTURADA_FE'
WHERE EXISTS (SELECT 1 FROM factura_detalles_origen fdo WHERE fdo.orden_de_servicio_id = o.id);

DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='chk_venta_estado_facturacion') THEN
        ALTER TABLE venta ADD CONSTRAINT chk_venta_estado_facturacion
        CHECK (estado_facturacion IN ('PENDIENTE_FE','FACTURADA_FE','ERROR_DIAN'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname='chk_orden_estado_facturacion') THEN
        ALTER TABLE orden_de_servicio ADD CONSTRAINT chk_orden_estado_facturacion
        CHECK (estado_facturacion IN ('PENDIENTE_FE','FACTURADA_FE','ERROR_DIAN'));
    END IF;
END $$;

CREATE TABLE IF NOT EXISTS factura_lineas (
    id BIGSERIAL PRIMARY KEY,
    factura_id BIGINT NOT NULL REFERENCES facturas(id_factura) ON DELETE CASCADE,
    tipo_item VARCHAR(20) NOT NULL,
    codigo VARCHAR(50) NOT NULL,
    descripcion VARCHAR(500) NOT NULL,
    cantidad NUMERIC(14,2) NOT NULL,
    precio_unitario NUMERIC(14,2) NOT NULL,
    porcentaje_iva NUMERIC(5,2) NOT NULL DEFAULT 0,
    subtotal NUMERIC(14,2) NOT NULL,
    valor_iva NUMERIC(14,2) NOT NULL,
    total NUMERIC(14,2) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_factura_lineas_factura ON factura_lineas(factura_id);
