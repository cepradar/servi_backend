-- Solo puede existir una venta ABIERTA por orden de servicio.
CREATE UNIQUE INDEX IF NOT EXISTS uk_venta_orden_abierta
    ON venta (orden_de_servicio_id)
    WHERE estado = 'ABIERTA';