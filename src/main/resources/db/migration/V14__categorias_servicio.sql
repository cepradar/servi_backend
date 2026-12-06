CREATE TABLE IF NOT EXISTS categorias_servicio (
    id          BIGSERIAL PRIMARY KEY,
    nombre      VARCHAR(80) NOT NULL UNIQUE,
    descripcion TEXT,
    activo       BOOLEAN NOT NULL DEFAULT TRUE
);

INSERT INTO categorias_servicio (nombre, descripcion, activo)
VALUES
    ('DIAGNOSTICO', 'Evaluación y diagnóstico técnico', TRUE),
    ('MANTENIMIENTO', 'Mantenimiento preventivo o correctivo', TRUE),
    ('REPARACION', 'Reparación de equipos', TRUE),
    ('INSTALACION', 'Instalación o configuración', TRUE),
    ('REVISION', 'Revisión técnica', TRUE),
    ('OTRO', 'Otros servicios', TRUE)
ON CONFLICT (nombre) DO NOTHING;

INSERT INTO categorias_servicio (nombre, descripcion, activo)
SELECT DISTINCT UPPER(TRIM(s.categoria_servicio)), 'Migrada desde el catálogo de servicios', TRUE
FROM servicio s
WHERE s.categoria_servicio IS NOT NULL
  AND TRIM(s.categoria_servicio) <> ''
ON CONFLICT (nombre) DO NOTHING;
