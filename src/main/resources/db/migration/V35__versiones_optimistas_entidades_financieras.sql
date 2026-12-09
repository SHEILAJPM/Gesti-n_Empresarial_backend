-- Bloqueo optimista para evitar que una edición sobrescriba cambios concurrentes.
-- DEFAULT 0 conserva todos los registros existentes y coincide con @Version de JPA.
ALTER TABLE clientes ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE productos ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE proveedores ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE compras ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE pagos ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
