ALTER TABLE orden_de_servicio
    ADD COLUMN IF NOT EXISTS notificacion_garantia BOOLEAN NOT NULL DEFAULT FALSE;