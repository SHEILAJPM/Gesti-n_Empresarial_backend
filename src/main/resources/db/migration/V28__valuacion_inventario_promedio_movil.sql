-- Valuación de inventarios por promedio ponderado móvil (LIR, art. 62; NIC 2).
-- Los saldos históricos quedan en cero hasta ingresar un costo de apertura documentado.
ALTER TABLE productos ADD COLUMN costo_promedio_unitario NUMERIC(14, 4) NOT NULL DEFAULT 0;
ALTER TABLE movimientos_stock ADD COLUMN costo_unitario NUMERIC(14, 4) NOT NULL DEFAULT 0;
ALTER TABLE movimientos_stock ADD COLUMN costo_total NUMERIC(14, 4) NOT NULL DEFAULT 0;
ALTER TABLE productos ADD CONSTRAINT ck_productos_costo_promedio CHECK (costo_promedio_unitario >= 0);
ALTER TABLE movimientos_stock ADD CONSTRAINT ck_movimientos_costo CHECK (costo_unitario >= 0 AND costo_total >= 0);
