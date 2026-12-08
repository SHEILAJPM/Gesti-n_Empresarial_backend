-- Anulación con trazabilidad. Los valores conservan DEFAULT para las compras existentes.
ALTER TABLE compras ADD COLUMN anulada BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE compras ADD COLUMN anulada_en TIMESTAMP;
ALTER TABLE compras ADD COLUMN anulada_por VARCHAR(50);
ALTER TABLE compras ADD COLUMN motivo_anulacion VARCHAR(300);
ALTER TABLE compras ADD COLUMN numero_comprobante_activo VARCHAR(20);
UPDATE compras SET numero_comprobante_activo = numero_comprobante WHERE anulada = FALSE;
ALTER TABLE compras DROP CONSTRAINT uk_compras_proveedor_numero;
CREATE UNIQUE INDEX uk_compras_proveedor_numero_activo
    ON compras (proveedor_id, numero_comprobante_activo);
