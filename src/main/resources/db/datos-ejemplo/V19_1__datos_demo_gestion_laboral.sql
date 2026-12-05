-- Gestión laboral de demostración (solo perfil "local"): horas extra de Rosa en noviembre, un adelanto de sueldo
-- y una retención judicial por alimentos para Ana. Aparecen en la planilla de noviembre al generarla.
INSERT INTO sobretiempos (trabajador_id, fecha, horas, motivo, registrado_por, registrado_en) VALUES
  ((SELECT id FROM trabajadores WHERE documento_identidad = '41234567'), DATE '2026-11-18', 2.50, 'Cierre de ventas de campaña', 'rrhh1', TIMESTAMP '2026-11-19 09:00:00'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '41234567'), DATE '2026-11-25', 3.00, 'Inventario de fin de mes', 'rrhh1', TIMESTAMP '2026-11-26 09:00:00');

INSERT INTO descuentos_programados (trabajador_id, tipo, cuota, porcentaje, saldo, desde, hasta, referencia, activo, registrado_por, registrado_en) VALUES
  ((SELECT id FROM trabajadores WHERE documento_identidad = '41234567'), 'ADELANTO', 200.00, NULL, 600.00, DATE '2026-11-01', NULL,
   'Solicitud de adelanto firmada el 05/11/2026', TRUE, 'rrhh1', TIMESTAMP '2026-11-05 10:00:00'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '43456789'), 'RETENCION_ALIMENTOS', NULL, 20.00, NULL, DATE '2026-11-01', NULL,
   'Exp. 01234-2026-0-1801-JP-FC-02 (Juzgado de Paz Letrado)', TRUE, 'rrhh1', TIMESTAMP '2026-11-03 11:00:00');
