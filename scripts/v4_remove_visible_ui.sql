-- =============================================================================
-- Migración v4: Eliminar columna de visibilidad UI en tabla permisos
-- Nota: Ejecutar en la base de datos de producción solo después de respaldo.
-- =============================================================================

BEGIN;

-- Eliminar variantes posibles del nombre de columna para cubrir mayúsculas y variantes
ALTER TABLE permisos DROP COLUMN IF EXISTS ui_visible;
ALTER TABLE permisos DROP COLUMN IF EXISTS visible_ui;
ALTER TABLE permisos DROP COLUMN IF EXISTS "VISIBLE_UI";

COMMIT;

-- Fin de migración
