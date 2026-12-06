ALTER TABLE servicio
    ADD COLUMN IF NOT EXISTS categoria_servicio_id BIGINT;

UPDATE servicio s
SET categoria_servicio_id = cs.id
FROM categorias_servicio cs
WHERE s.categoria_servicio_id IS NULL
  AND UPPER(TRIM(cs.nombre)) = UPPER(TRIM(s.categoria_servicio));

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM servicio WHERE categoria_servicio_id IS NULL) THEN
        RAISE EXCEPTION 'Existen servicios sin una categoria de servicio valida; revise los datos antes de continuar.';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_servicio_categoria_servicio') THEN
        ALTER TABLE servicio
            ADD CONSTRAINT fk_servicio_categoria_servicio
            FOREIGN KEY (categoria_servicio_id) REFERENCES categorias_servicio(id);
    END IF;
END;
$$;

ALTER TABLE servicio
    ALTER COLUMN categoria_servicio_id SET NOT NULL;

CREATE INDEX IF NOT EXISTS idx_servicio_categoria_servicio
    ON servicio (categoria_servicio_id);
