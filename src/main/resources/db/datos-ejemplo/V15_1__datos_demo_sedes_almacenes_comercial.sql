-- Datos de demostración de sedes, almacenes, cotizaciones, órdenes de compra, banco y metas: solo perfil "local".

-- Segunda sede (Callao). Miguel (Almacén) marca allí.
INSERT INTO sedes (nombre, direccion, latitud, longitud, radio_metros, precision_maxima, activa,
                   hora_entrada, hora_salida, tolerancia_minutos) VALUES
  ('Sucursal Callao', 'Av. Sáenz Peña 250, Callao', -12.0566000, -77.1181000, 250, 100, TRUE,
   TIME '07:00:00', TIME '16:00:00', 10);
UPDATE trabajadores SET sede_id = (SELECT id FROM sedes WHERE nombre = 'Sucursal Callao') WHERE documento_identidad = '42345678';

-- Almacén de la sucursal con 20 archivadores trasladados desde el principal
INSERT INTO almacenes (codigo, nombre, direccion, sede_id, principal, activo) VALUES
  ('CALLAO', 'Almacén Callao', 'Av. Sáenz Peña 250, Callao', (SELECT id FROM sedes WHERE nombre = 'Sucursal Callao'), FALSE, TRUE);

UPDATE stock_almacen SET stock = stock - 20
WHERE producto_id = (SELECT id FROM productos WHERE codigo = 'P-003') AND almacen_id = (SELECT id FROM almacenes WHERE codigo = 'PRINCIPAL');
INSERT INTO stock_almacen (producto_id, almacen_id, stock) VALUES
  ((SELECT id FROM productos WHERE codigo = 'P-003'), (SELECT id FROM almacenes WHERE codigo = 'CALLAO'), 20);
INSERT INTO movimientos_stock (producto_id, fecha, tipo, motivo, cantidad, saldo, referencia, registrado_por, almacen_id, saldo_almacen) VALUES
  ((SELECT id FROM productos WHERE codigo = 'P-003'), TIMESTAMP '2026-11-05 10:00:00', 'SALIDA', 'TRASLADO_SALIDA', 20, 60,
   'Almacén principal → Almacén Callao', 'almacen1', (SELECT id FROM almacenes WHERE codigo = 'PRINCIPAL'), 40),
  ((SELECT id FROM productos WHERE codigo = 'P-003'), TIMESTAMP '2026-11-05 10:00:00', 'ENTRADA', 'TRASLADO_ENTRADA', 20, 60,
   'Almacén principal → Almacén Callao', 'almacen1', (SELECT id FROM almacenes WHERE codigo = 'CALLAO'), 20);

-- Cotización enviada por la vendedora, vigente hasta fin de mes
INSERT INTO cotizaciones (numero, cliente_id, fecha, valida_hasta, estado, observaciones, monto_sin_igv, igv, monto_total,
                          tasa_aplicada, creada_por, creada_en) VALUES
  ('COT-000001', (SELECT id FROM clientes WHERE documento = '20555666777'), DATE '2026-11-12', DATE '2026-11-30', 'ENVIADA',
   'Precio incluye entrega en Lima', 805.00, 144.90, 949.90, 0.1800, 'vendedor1', TIMESTAMP '2026-11-12 11:20:00');
INSERT INTO cotizacion_items (cotizacion_id, orden, producto_id, codigo, descripcion, unidad, cantidad, valor_unitario, valor_venta) VALUES
  ((SELECT id FROM cotizaciones WHERE numero = 'COT-000001'), 1, (SELECT id FROM productos WHERE codigo = 'P-001'), 'P-001',
   'Papel bond A4 75 g (paquete x 500)', 'NIU', 25, 16.10, 402.50),
  ((SELECT id FROM cotizaciones WHERE numero = 'COT-000001'), 2, (SELECT id FROM productos WHERE codigo = 'S-001'), 'S-001',
   'Servicio de mantenimiento de equipos', 'ZZ', 1, 150.00, 150.00),
  ((SELECT id FROM cotizaciones WHERE numero = 'COT-000001'), 3, (SELECT id FROM productos WHERE codigo = 'P-003'), 'P-003',
   'Archivador de palanca lomo ancho', 'NIU', 33, 7.65, 252.45);
UPDATE cotizaciones SET monto_sin_igv = 804.95, igv = 144.89, monto_total = 949.84 WHERE numero = 'COT-000001';

-- Orden de compra pedida por Almacén, pendiente de aprobación de Contabilidad (reponer tóner y sillas)
INSERT INTO ordenes_compra (numero, proveedor_id, fecha, fecha_entrega, estado, observaciones, monto_sin_igv, igv, monto_total,
                            tasa_aplicada, creada_por, creada_en) VALUES
  ('OC-000001', (SELECT id FROM proveedores WHERE ruc = '20123456789'), DATE '2026-11-14', DATE '2026-11-25', 'PENDIENTE',
   'Stock bajo de tóner y sillas agotadas', 1310.00, 235.80, 1545.80, 0.1800, 'almacen1', TIMESTAMP '2026-11-14 09:30:00');
INSERT INTO orden_compra_items (orden_id, orden, producto_id, codigo, descripcion, unidad, cantidad, costo_unitario, subtotal) VALUES
  ((SELECT id FROM ordenes_compra WHERE numero = 'OC-000001'), 1, (SELECT id FROM productos WHERE codigo = 'P-002'), 'P-002',
   'Tóner HP 85A negro', 'NIU', 6, 120.00, 720.00),
  ((SELECT id FROM ordenes_compra WHERE numero = 'OC-000001'), 2, (SELECT id FROM productos WHERE codigo = 'P-004'), 'P-004',
   'Silla ergonómica de oficina', 'NIU', 2, 295.00, 590.00);

-- Metas de noviembre: Rosa (vendedor1) S/ 2,000 sin IGV, 3 % de comisión si llega al 80 %
INSERT INTO metas_vendedor (usuario, anio, mes, meta, porcentaje_comision, umbral) VALUES
  ('vendedor1', 2026, 11, 2000.00, 0.0300, 0.8000),
  ('vendedor1', 2026, 10, 1500.00, 0.0300, 0.8000);

-- Extracto bancario de noviembre: una comisión del banco y un abono por identificar (para conciliar a mano)
INSERT INTO movimientos_bancarios (fecha, descripcion, referencia, monto, importado_por, importado_en) VALUES
  (DATE '2026-11-03', 'COMISION MANTENIMIENTO CUENTA', NULL, -15.00, 'contabilidad1', TIMESTAMP '2026-11-14 18:00:00'),
  (DATE '2026-11-10', 'ITF', NULL, -0.25, 'contabilidad1', TIMESTAMP '2026-11-14 18:00:00'),
  (DATE '2026-11-11', 'ABONO TRANSF COMERCIAL LIMA SAC', 'OP-778812', 300.00, 'contabilidad1', TIMESTAMP '2026-11-14 18:00:00');
