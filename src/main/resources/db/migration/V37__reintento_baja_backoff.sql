-- Próximo momento válido para reintentar una comunicación de baja fallida o pendiente.
ALTER TABLE ventas ADD COLUMN baja_siguiente_intento TIMESTAMP;
