CREATE TABLE IF NOT EXISTS envases_facturacion (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(30) NOT NULL UNIQUE,
    nombre VARCHAR(120) NOT NULL,
    razon_social VARCHAR(160) NOT NULL,
    nit VARCHAR(30) NOT NULL,
    direccion VARCHAR(200),
    ciudad VARCHAR(100),
    telefono VARCHAR(30),
    correo VARCHAR(120),
    responsabilidad_fiscal VARCHAR(120),
    prefijo VARCHAR(10) NOT NULL,
    consecutivo BIGINT NOT NULL DEFAULT 0,
    rango_desde BIGINT NOT NULL DEFAULT 1,
    rango_hasta BIGINT NOT NULL DEFAULT 999999999,
    resolucion_numero VARCHAR(40),
    resolucion_fecha DATE,
    vigencia_meses INTEGER,
    habilitado BOOLEAN NOT NULL DEFAULT TRUE,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    predeterminado BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT NOW(),
    fecha_actualizacion TIMESTAMP NOT NULL DEFAULT NOW()
);

INSERT INTO envases_facturacion (
    codigo, nombre, razon_social, nit, direccion, ciudad, telefono, correo,
    responsabilidad_fiscal, prefijo, consecutivo, rango_desde, rango_hasta,
    resolucion_numero, habilitado, activo, predeterminado
)
SELECT 'DEFAULT', 'Envase principal',
       COALESCE((SELECT razon_social FROM company ORDER BY id LIMIT 1), 'EMPRESA PRINCIPAL'),
       COALESCE((SELECT nit FROM company ORDER BY id LIMIT 1), 'SIN-NIT'),
       (SELECT direccion FROM company ORDER BY id LIMIT 1),
       (SELECT ci.nombre FROM company c LEFT JOIN ciudades ci ON ci.ciudad_cod = c.ciudad_cod ORDER BY c.id LIMIT 1),
       (SELECT telefono FROM company ORDER BY id LIMIT 1),
       (SELECT correo FROM company ORDER BY id LIMIT 1),
       (SELECT numero_regimen FROM company ORDER BY id LIMIT 1),
       COALESCE((SELECT valor FROM configuracion_global WHERE clave = 'facturacion.prefijo'), 'INT'),
       COALESCE(NULLIF((SELECT valor FROM configuracion_global WHERE clave = 'facturacion.consecutivo'), '')::BIGINT, 0),
       1, 999999999, '',
       COALESCE(NULLIF((SELECT valor FROM configuracion_global WHERE clave = 'facturacion.habilitada'), '')::BOOLEAN, TRUE),
       TRUE, TRUE
WHERE NOT EXISTS (SELECT 1 FROM envases_facturacion);

CREATE UNIQUE INDEX IF NOT EXISTS uq_envase_facturacion_predeterminado
    ON envases_facturacion (predeterminado)
    WHERE predeterminado = TRUE;

ALTER TABLE sedes
    ADD COLUMN IF NOT EXISTS envase_facturacion_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_sede_envase_facturacion') THEN
        ALTER TABLE sedes ADD CONSTRAINT fk_sede_envase_facturacion
            FOREIGN KEY (envase_facturacion_id) REFERENCES envases_facturacion(id);
    END IF;
END;
$$;

CREATE INDEX IF NOT EXISTS idx_sede_envase_facturacion ON sedes(envase_facturacion_id);

ALTER TABLE facturas
    ADD COLUMN IF NOT EXISTS envase_facturacion_id BIGINT,
    ADD COLUMN IF NOT EXISTS emisor_razon_social VARCHAR(160),
    ADD COLUMN IF NOT EXISTS emisor_nit VARCHAR(30),
    ADD COLUMN IF NOT EXISTS emisor_direccion VARCHAR(200),
    ADD COLUMN IF NOT EXISTS emisor_ciudad VARCHAR(100),
    ADD COLUMN IF NOT EXISTS emisor_telefono VARCHAR(30),
    ADD COLUMN IF NOT EXISTS emisor_correo VARCHAR(120),
    ADD COLUMN IF NOT EXISTS emisor_responsabilidad_fiscal VARCHAR(120),
    ADD COLUMN IF NOT EXISTS resolucion_fecha DATE,
    ADD COLUMN IF NOT EXISTS rango_desde BIGINT,
    ADD COLUMN IF NOT EXISTS rango_hasta BIGINT,
    ADD COLUMN IF NOT EXISTS vigencia_meses INTEGER;

UPDATE facturas f
SET envase_facturacion_id = e.id,
    emisor_razon_social = e.razon_social,
    emisor_nit = e.nit,
    emisor_direccion = e.direccion,
    emisor_ciudad = e.ciudad,
    emisor_telefono = e.telefono,
    emisor_correo = e.correo,
    emisor_responsabilidad_fiscal = e.responsabilidad_fiscal,
    rango_desde = e.rango_desde,
    rango_hasta = e.rango_hasta,
    vigencia_meses = e.vigencia_meses,
    resolucion_fecha = e.resolucion_fecha
FROM envases_facturacion e
WHERE e.predeterminado = TRUE
  AND f.envase_facturacion_id IS NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_factura_envase_facturacion') THEN
        ALTER TABLE facturas ADD CONSTRAINT fk_factura_envase_facturacion
            FOREIGN KEY (envase_facturacion_id) REFERENCES envases_facturacion(id);
    END IF;
END;
$$;

CREATE INDEX IF NOT EXISTS idx_factura_envase_facturacion ON facturas(envase_facturacion_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_factura_envase_prefijo_numero
    ON facturas(envase_facturacion_id, prefijo, numero)
    WHERE envase_facturacion_id IS NOT NULL;
