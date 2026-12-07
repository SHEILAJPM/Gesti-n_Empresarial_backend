INSERT INTO parametros_normativos (codigo, categoria, valor, tipo_dato, descripcion, vigente_desde, fuente_normativa, activo)
VALUES ('SEGURIDAD_MONTO_DOBLE_APROBACION', 'SEGURIDAD', '5000.00', 'DECIMAL',
        'Umbral de doble aprobacion usado por las pruebas', DATE '2026-01-01', 'politica de pruebas', TRUE);

INSERT INTO parametros_normativos (codigo, categoria, valor, tipo_dato, descripcion, vigente_desde, fuente_normativa, activo)
VALUES
('RMV', 'LABORAL', '1230.00', 'DECIMAL', 'RMV de prueba', DATE '2026-10-01', 'semilla de pruebas', TRUE),
('UIT', 'LABORAL', '5500.00', 'DECIMAL', 'UIT de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('RMA', 'LABORAL', '12732.70', 'DECIMAL', 'RMA de prueba', DATE '2026-10-01', 'semilla de pruebas', TRUE),
('ONP', 'LABORAL', '0.1300', 'DECIMAL', 'ONP de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_APORTE', 'LABORAL', '0.1000', 'DECIMAL', 'Aporte AFP de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_SEGURO', 'LABORAL', '0.0137', 'DECIMAL', 'Seguro AFP de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('ESSALUD', 'LABORAL', '0.0900', 'DECIMAL', 'EsSalud de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('ASIGNACION_FAMILIAR', 'LABORAL', '0.1000', 'DECIMAL', 'Asignación familiar de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_HABITAT_FLUJO', 'LABORAL', '0.0147', 'DECIMAL', 'Habitat flujo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_INTEGRA_FLUJO', 'LABORAL', '0.0155', 'DECIMAL', 'Integra flujo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_PRIMA_FLUJO', 'LABORAL', '0.0160', 'DECIMAL', 'Prima flujo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_PROFUTURO_FLUJO', 'LABORAL', '0.0169', 'DECIMAL', 'Profuturo flujo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_HABITAT_SALDO', 'LABORAL', '0.0125', 'DECIMAL', 'Habitat saldo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_INTEGRA_SALDO', 'LABORAL', '0.0078', 'DECIMAL', 'Integra saldo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_PRIMA_SALDO', 'LABORAL', '0.0125', 'DECIMAL', 'Prima saldo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE),
('AFP_PROFUTURO_SALDO', 'LABORAL', '0.0068', 'DECIMAL', 'Profuturo saldo de prueba', DATE '2026-01-01', 'semilla de pruebas', TRUE);
