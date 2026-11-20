-- Datos de demostración para recorrer los flujos de cada rol: solo perfil "local".
-- Las cuentas vendedor1, almacen1 y trabajador1 las crea UsuariosDemoInicializador y se ligan
-- a estas fichas por DNI (ver README, "Cuentas de prueba").

-- Personal: tres fichas para las cuentas de personal y dos más para planilla y asistencia
INSERT INTO trabajadores (nombres, documento_identidad, cargo, area, estado, fecha_nacimiento, telefono, correo,
                          direccion, fecha_ingreso, sueldo, sistema_pension, afp, banco, numero_cuenta) VALUES
  ('Rosa Quispe Huamán',     '41234567', 'Vendedora',          'Comercial',      'ACTIVO', DATE '1992-03-14', '987654321', 'rosa.quispe@demo.pe',
   'Jr. Junín 450, Lima',     DATE '2024-02-01', 1800.00, 'AFP', 'Integra',  'BCP', '19123456789012'),
  ('Miguel Torres Salazar',  '42345678', 'Almacenero',         'Almacén',        'ACTIVO', DATE '1988-11-02', '976543210', 'miguel.torres@demo.pe',
   'Av. Colonial 1020, Lima', DATE '2023-06-15', 1600.00, 'ONP', NULL,       'BBVA', '0011014502000123'),
  ('Ana Flores Ramírez',     '43456789', 'Asistente operativa', 'Operaciones',   'ACTIVO', DATE '1998-07-21', '965432109', 'ana.flores@demo.pe',
   'Calle Los Pinos 230, Lima', DATE '2025-01-10', 1300.00, 'AFP', 'Prima',  'Interbank', '2003001234567'),
  ('Jorge Castillo Vega',    '44567890', 'Analista contable',  'Contabilidad',   'ACTIVO', DATE '1990-05-30', '954321098', 'jorge.castillo@demo.pe',
   'Av. Brasil 2100, Lima',   DATE '2022-09-01', 3200.00, 'AFP', 'Habitat',  'BCP', '19198765432109'),
  ('Pedro Ríos Mendoza',     '45678901', 'Repartidor',         'Logística',      'ACTIVO', DATE '1995-12-08', '943210987', NULL,
   NULL,                      DATE '2025-08-18', 1130.00, NULL,  NULL,       NULL,  NULL);

-- Documentos con vencimiento: uno vencido y otro por vencer, para ver las alertas
INSERT INTO documentos (trabajador_id, tipo, fecha_vencimiento) VALUES
  ((SELECT id FROM trabajadores WHERE documento_identidad = '42345678'), 'Certificado de salud', DATE '2026-10-31'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '41234567'), 'Contrato de trabajo',  DATE '2026-12-05'),
  ((SELECT id FROM trabajadores WHERE documento_identidad = '44567890'), 'Contrato de trabajo',  DATE '2027-08-31');

-- Sede de la empresa (Plaza de Armas de Lima). El radio es amplio para poder probar la marcación.
INSERT INTO sedes (nombre, direccion, latitud, longitud, radio_metros, precision_maxima, activa,
                   hora_entrada, hora_salida, tolerancia_minutos) VALUES
  ('Oficina principal', 'Jr. de la Unión 300, Cercado de Lima', -12.0463731, -77.0427934, 300, 100, TRUE,
   TIME '08:00:00', TIME '17:00:00', 10);

-- Catálogo: productos con stock (uno bajo el mínimo y otro agotado) y un servicio sin stock
INSERT INTO productos (codigo, descripcion, unidad, valor_unitario, activo, stock, stock_minimo) VALUES
  ('P-001', 'Papel bond A4 75 g (paquete x 500)', 'NIU',  16.10, TRUE, 120, 20),
  ('P-002', 'Tóner HP 85A negro',                 'NIU', 169.49, TRUE,   4,  5),
  ('P-003', 'Archivador de palanca lomo ancho',   'NIU',   7.63, TRUE,  60, 10),
  ('P-004', 'Silla ergonómica de oficina',        'NIU', 338.98, TRUE,   0,  2),
  ('P-005', 'Cable UTP Cat 6 (metro)',            'MTR',   1.27, TRUE, 305, 50),
  ('S-001', 'Servicio de mantenimiento de equipos', 'ZZ', 150.00, TRUE,   0,  0);

-- Saldo inicial en el kárdex de los productos que tienen stock
INSERT INTO movimientos_stock (producto_id, fecha, tipo, motivo, cantidad, saldo, referencia, observacion, registrado_por)
SELECT id, TIMESTAMP '2026-10-01 09:00:00', 'ENTRADA', 'SALDO_INICIAL', stock, stock, NULL,
       'Inventario inicial (datos de demostración)', 'admin'
FROM productos
WHERE stock > 0;
