-- Plazos configurables de comunicación de baja según la regla de cada tipo de CPE.
INSERT INTO parametros_normativos (codigo, categoria, valor, tipo_dato, descripcion, vigente_desde,
                                  fuente_normativa, activo)
VALUES
    ('PLAZO_BAJA_FACTURA_DIAS', 'TRIBUTARIO', '7', 'NUMERO',
     'Días calendario desde la emisión para comunicar la baja de una factura electrónica aceptada',
     DATE '2026-01-01', 'SUNAT: RS 000048-2026/SUNAT, plazo de comunicación de baja', TRUE),
    ('PLAZO_BAJA_BOLETA_DIAS', 'TRIBUTARIO', '0', 'NUMERO',
     'Días calendario desde la emisión para comunicar la baja de una boleta electrónica mediante resumen diario',
     DATE '2026-01-01', 'SUNAT: comunicación en el resumen diario correspondiente al día de emisión', TRUE);
