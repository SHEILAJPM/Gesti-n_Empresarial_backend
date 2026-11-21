-- Historial de vacaciones de demostración (solo perfil "local"), para ver cada caso del rol vacacional:
--   Jorge (ingreso 01/09/2022): gozó sus dos primeros periodos; el tercero ya está ganado y sin programar → "necesita descanso"
--   Miguel (ingreso 15/06/2023): gozó el primero y 15 días del segundo; le quedan 15 sin programar
--   Rosa (ingreso 01/02/2024): gozó el primero; del segundo tiene 11 días solicitados para diciembre
--   Ana (ingreso 10/01/2025): ganó su primer periodo y no ha programado nada; vence el 09/01/2027 → por vencer
--   Pedro (ingreso 18/08/2025): todavía no cumple un año
INSERT INTO ausencias (trabajador_id, tipo, desde, hasta, motivo, estado, solicitada_por, solicitada_en, resuelta_por, resuelta_en) VALUES
  ((SELECT id FROM trabajadores WHERE documento_identidad = '44567890'), 'VACACIONES', DATE '2023-12-01', DATE '2023-12-30',
   'Vacaciones del periodo 2022-2023', 'APROBADA', 'rrhh1', TIMESTAMP '2023-11-02 10:00:00', 'rrhh1', TIMESTAMP '2023-11-02 10:00:00'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '44567890'), 'VACACIONES', DATE '2024-12-01', DATE '2024-12-30',
   'Vacaciones del periodo 2023-2024', 'APROBADA', 'rrhh1', TIMESTAMP '2024-11-04 10:00:00', 'rrhh1', TIMESTAMP '2024-11-04 10:00:00'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '42345678'), 'VACACIONES', DATE '2024-07-01', DATE '2024-07-30',
   'Vacaciones del periodo 2023-2024', 'APROBADA', 'rrhh1', TIMESTAMP '2024-06-03 10:00:00', 'rrhh1', TIMESTAMP '2024-06-03 10:00:00'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '42345678'), 'VACACIONES', DATE '2025-12-15', DATE '2025-12-29',
   'Primera mitad del periodo 2024-2025', 'APROBADA', 'rrhh1', TIMESTAMP '2025-11-20 10:00:00', 'rrhh1', TIMESTAMP '2025-11-20 10:00:00'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '41234567'), 'VACACIONES', DATE '2025-03-01', DATE '2025-03-30',
   'Vacaciones del periodo 2024-2025', 'APROBADA', 'rrhh1', TIMESTAMP '2025-02-03 10:00:00', 'rrhh1', TIMESTAMP '2025-02-03 10:00:00');

-- Rosa trabaja de lunes a sábado (récord de 260 días)
UPDATE trabajadores SET dias_por_semana = 6 WHERE documento_identidad = '41234567';
