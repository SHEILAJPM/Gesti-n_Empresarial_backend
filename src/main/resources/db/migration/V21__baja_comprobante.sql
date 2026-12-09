-- Comunicación de baja de comprobantes anulados. Antes solo se guardaba un texto en sunat_mensaje:
-- si el proveedor fallaba, la baja se perdía. Ahora tiene estado, intentos y fechas para reintentarla.
-- Las ventas anuladas antes de esta migración quedan en NO_REQUERIDA (no se envían bajas históricas solas).
ALTER TABLE ventas ADD COLUMN baja_estado VARCHAR(12) DEFAULT 'NO_REQUERIDA' NOT NULL;
ALTER TABLE ventas ADD COLUMN baja_intentos INTEGER DEFAULT 0 NOT NULL;
ALTER TABLE ventas ADD COLUMN baja_fecha_ultimo_intento TIMESTAMP;
ALTER TABLE ventas ADD COLUMN baja_fecha_aceptacion TIMESTAMP;
ALTER TABLE ventas ADD COLUMN baja_mensaje VARCHAR(500);

ALTER TABLE ventas ADD CONSTRAINT ck_ventas_baja_estado
    CHECK (baja_estado IN ('NO_REQUERIDA', 'PENDIENTE', 'ACEPTADA', 'ERROR'));

CREATE INDEX idx_ventas_baja_estado ON ventas (baja_estado);
