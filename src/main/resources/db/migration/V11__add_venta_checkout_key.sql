ALTER TABLE venta
    ADD COLUMN IF NOT EXISTS checkout_key VARCHAR(36);

CREATE UNIQUE INDEX IF NOT EXISTS uq_venta_checkout_key
    ON venta (checkout_key)
    WHERE checkout_key IS NOT NULL;
