ALTER TABLE report_templates
    DROP CONSTRAINT IF EXISTS report_templates_tipo_documento_check;

ALTER TABLE report_templates
    ADD CONSTRAINT report_templates_tipo_documento_check
    CHECK (
        tipo_documento IS NULL
        OR tipo_documento IN (
            'FACTURA_VENTA',
            'FACTURA_ELECTRONICA',
            'ORDEN_SERVICIO',
            'ORDEN_INGRESO',
            'COTIZACION',
            'RECIBO',
            'KARDEX',
            'REPORTE_STOCK',
            'ESTADO_CUENTA',
            'HISTORIAL_COMPRAS',
            'GENERICO'
        )
    );