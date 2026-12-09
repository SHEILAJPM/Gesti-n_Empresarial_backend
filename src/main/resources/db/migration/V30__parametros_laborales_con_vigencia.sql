-- Legal payroll values have an effective period and are resolved for the payroll month.
ALTER TABLE parametros_normativos DROP CONSTRAINT ck_parametros_normativos_categoria;
ALTER TABLE parametros_normativos ADD CONSTRAINT ck_parametros_normativos_categoria CHECK (categoria IN (
    'TRIBUTARIO', 'LABORAL', 'SIRE', 'PLE', 'SEGURIDAD', 'RETENCION', 'CONTABILIDAD', 'DEPRECIACION'
));

INSERT INTO parametros_normativos
    (codigo, categoria, valor, tipo_dato, descripcion, vigente_desde, vigente_hasta, fuente_normativa, activo)
VALUES
    ('RMV', 'LABORAL', '1130.00', 'DECIMAL', 'Remuneracion minima vital', DATE '2025-01-01', DATE '2026-09-30', 'D.S. N.° 006-2024-TR', TRUE),
    ('RMV', 'LABORAL', '1230.00', 'DECIMAL', 'Remuneracion minima vital', DATE '2026-10-01', NULL, 'D.S. N.° 015-2026-TR', TRUE),
    ('UIT', 'LABORAL', '5500.00', 'DECIMAL', 'Unidad impositiva tributaria para calculos de quinta categoria', DATE '2026-01-01', DATE '2026-12-31', 'D.S. N.° 301-2025-EF', TRUE),
    ('RMA', 'LABORAL', '12732.70', 'DECIMAL', 'Remuneracion maxima asegurable AFP', DATE '2026-10-01', DATE '2026-12-31', 'SBS, comisiones y primas SPP, devengue 2026-10', TRUE),
    ('ONP', 'LABORAL', '0.1300', 'DECIMAL', 'Aporte obligatorio al Sistema Nacional de Pensiones', DATE '2026-01-01', NULL, 'D.L. N.° 19990', TRUE),
    ('AFP_APORTE', 'LABORAL', '0.1000', 'DECIMAL', 'Aporte obligatorio al fondo AFP', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP', TRUE),
    ('AFP_SEGURO', 'LABORAL', '0.0137', 'DECIMAL', 'Prima de seguro AFP', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('ESSALUD', 'LABORAL', '0.0900', 'DECIMAL', 'Aporte del empleador a EsSalud', DATE '2026-01-01', NULL, 'Ley N.° 26790', TRUE),
    ('ASIGNACION_FAMILIAR', 'LABORAL', '0.1000', 'DECIMAL', 'Asignacion familiar como proporcion de la RMV', DATE '2026-01-01', NULL, 'Ley N.° 25129', TRUE),
    ('AFP_HABITAT_FLUJO', 'LABORAL', '0.0147', 'DECIMAL', 'Comision AFP Habitat sobre flujo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_INTEGRA_FLUJO', 'LABORAL', '0.0155', 'DECIMAL', 'Comision AFP Integra sobre flujo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_PRIMA_FLUJO', 'LABORAL', '0.0160', 'DECIMAL', 'Comision AFP Prima sobre flujo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_PROFUTURO_FLUJO', 'LABORAL', '0.0169', 'DECIMAL', 'Comision AFP Profuturo sobre flujo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_HABITAT_SALDO', 'LABORAL', '0.0125', 'DECIMAL', 'Comision anual AFP Habitat sobre saldo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_INTEGRA_SALDO', 'LABORAL', '0.0078', 'DECIMAL', 'Comision anual AFP Integra sobre saldo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_PRIMA_SALDO', 'LABORAL', '0.0125', 'DECIMAL', 'Comision anual AFP Prima sobre saldo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE),
    ('AFP_PROFUTURO_SALDO', 'LABORAL', '0.0068', 'DECIMAL', 'Comision anual AFP Profuturo sobre saldo', DATE '2026-01-01', NULL, 'SBS, comisiones y primas SPP, devengue 2026-12', TRUE);
