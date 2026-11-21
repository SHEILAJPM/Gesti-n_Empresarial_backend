-- Jorge gozó también su tercer periodo (2024-2025) en diciembre de 2025: así su único pendiente es el cuarto,
-- ya ganado y sin programar ("necesita descanso"). Miguel queda como ejemplo de plazo vencido (indemnización).
INSERT INTO ausencias (trabajador_id, tipo, desde, hasta, motivo, estado, solicitada_por, solicitada_en, resuelta_por, resuelta_en) VALUES
  ((SELECT id FROM trabajadores WHERE documento_identidad = '44567890'), 'VACACIONES', DATE '2025-12-01', DATE '2025-12-30',
   'Vacaciones del periodo 2024-2025', 'APROBADA', 'rrhh1', TIMESTAMP '2025-11-03 10:00:00', 'rrhh1', TIMESTAMP '2025-11-03 10:00:00');
