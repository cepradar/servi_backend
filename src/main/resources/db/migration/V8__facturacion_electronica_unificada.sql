-- V8: Maestro de facturación electrónica DIAN unificada.
-- No modifica orden_de_servicio ni venta; solo las referencia.

-- (numeración por MAX(numero)+1 en el servicio)

CREATE TABLE IF NOT EXISTS facturas (
    id_factura        BIGSERIAL PRIMARY KEY,
    consecutivo_dian  VARCHAR(20)  NOT NULL UNIQUE,            -- FE-000037
    prefijo           VARCHAR(10)  NOT NULL DEFAULT 'FE',
    numero            BIGINT       NOT NULL,
    resolucion_numero VARCHAR(30)  NOT NULL,
    cufe              VARCHAR(128),
    qr_code           TEXT,
    tipo_origen       VARCHAR(30)  NOT NULL
        CHECK (tipo_origen IN ('ORDEN_SERVICIO_CON_VENTA','ORDEN_SERVICIO_PURO','VENTA_DIRECTA')),
    origen_id         VARCHAR(30)  NOT NULL,                   -- id de la OS, o de la venta si es VENTA_DIRECTA
    cliente_id        BIGINT,
    codigo_sede       VARCHAR(10),
    fecha_expedicion  TIMESTAMP    NOT NULL DEFAULT now(),
    fecha_vencimiento DATE,
    forma_pago        VARCHAR(20)  NOT NULL DEFAULT 'CONTADO',
    medio_pago        VARCHAR(30),
    subtotal          NUMERIC(14,2) NOT NULL,
    descuentos        NUMERIC(14,2) NOT NULL DEFAULT 0,
    iva               NUMERIC(14,2) NOT NULL DEFAULT 0,
    total             NUMERIC(14,2) NOT NULL,
    estado_dian       VARCHAR(20)  NOT NULL DEFAULT 'PENDIENTE'
        CHECK (estado_dian IN ('PENDIENTE','ENVIADA','APROBADA','RECHAZADA','ANULADA')),
    UNIQUE (prefijo, numero)
);

-- Trazabilidad: una factura -> una OS y/o N ventas. Cada documento solo puede facturarse una vez.
CREATE TABLE IF NOT EXISTS factura_detalles_origen (
    id                    BIGSERIAL PRIMARY KEY,
    id_factura            BIGINT      NOT NULL REFERENCES facturas(id_factura),
    orden_de_servicio_id  VARCHAR(25) REFERENCES orden_de_servicio(id),
    venta_id              VARCHAR(30) REFERENCES venta(id),
    CHECK (orden_de_servicio_id IS NOT NULL OR venta_id IS NOT NULL)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_fdo_orden ON factura_detalles_origen (orden_de_servicio_id)
    WHERE orden_de_servicio_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_fdo_venta ON factura_detalles_origen (venta_id)
    WHERE venta_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_fdo_factura ON factura_detalles_origen (id_factura);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'facturas_tipo_origen_check') THEN
        ALTER TABLE facturas
            ADD CONSTRAINT facturas_tipo_origen_check
            CHECK (tipo_origen IN ('ORDEN_SERVICIO_CON_VENTA','ORDEN_SERVICIO_PURO','VENTA_DIRECTA'));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'facturas_estado_dian_check') THEN
        ALTER TABLE facturas
            ADD CONSTRAINT facturas_estado_dian_check
            CHECK (estado_dian IN ('PENDIENTE','ENVIADA','APROBADA','RECHAZADA','ANULADA'));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'factura_detalles_origen_referencia_check') THEN
        ALTER TABLE factura_detalles_origen
            ADD CONSTRAINT factura_detalles_origen_referencia_check
            CHECK (orden_de_servicio_id IS NOT NULL OR venta_id IS NOT NULL);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_fdo_factura') THEN
        ALTER TABLE factura_detalles_origen
            ADD CONSTRAINT fk_fdo_factura
            FOREIGN KEY (id_factura) REFERENCES facturas(id_factura);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_fdo_orden') THEN
        ALTER TABLE factura_detalles_origen
            ADD CONSTRAINT fk_fdo_orden
            FOREIGN KEY (orden_de_servicio_id) REFERENCES orden_de_servicio(id);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_fdo_venta') THEN
        ALTER TABLE factura_detalles_origen
            ADD CONSTRAINT fk_fdo_venta
            FOREIGN KEY (venta_id) REFERENCES venta(id);
    END IF;
END;
$$;
