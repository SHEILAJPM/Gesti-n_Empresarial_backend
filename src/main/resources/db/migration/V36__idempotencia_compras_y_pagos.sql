-- Extiende las claves de idempotencia sin invalidar las solicitudes de venta existentes.
ALTER TABLE solicitudes_idempotentes ADD COLUMN recurso_tipo VARCHAR(20) NOT NULL DEFAULT 'VENTA';
ALTER TABLE solicitudes_idempotentes ADD COLUMN recurso_id BIGINT;
UPDATE solicitudes_idempotentes SET recurso_id = venta_id WHERE recurso_tipo = 'VENTA';
