ALTER TABLE trabajadores ADD COLUMN tipo_documento VARCHAR(15);
ALTER TABLE trabajadores ADD COLUMN nacionalidad VARCHAR(60);
ALTER TABLE trabajadores ADD COLUMN regimen_laboral VARCHAR(20);
ALTER TABLE trabajadores ADD COLUMN tipo_contrato VARCHAR(30);
ALTER TABLE trabajadores ADD COLUMN fin_contrato DATE;
ALTER TABLE trabajadores ADD COLUMN categoria_ocupacional VARCHAR(20);
ALTER TABLE trabajadores ADD COLUMN cuspp VARCHAR(12);
ALTER TABLE trabajadores ADD COLUMN tipo_comision_afp VARCHAR(15);
ALTER TABLE trabajadores ADD COLUMN eps BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE trabajadores ADD COLUMN sctr BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE trabajadores ADD COLUMN modalidad VARCHAR(20);
ALTER TABLE trabajadores ADD COLUMN discapacidad BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE trabajadores ADD COLUMN tipo_cuenta VARCHAR(20);

ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajador_tipo_documento
    CHECK (tipo_documento IS NULL OR tipo_documento IN ('DNI', 'CE', 'PASAPORTE'));
ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajador_regimen_laboral
    CHECK (regimen_laboral IS NULL OR regimen_laboral IN ('GENERAL', 'MICROEMPRESA', 'PEQUENA_EMPRESA'));
ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajador_categoria_ocupacional
    CHECK (categoria_ocupacional IS NULL OR categoria_ocupacional IN ('EMPLEADO', 'OBRERO', 'EJECUTIVO'));
ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajador_tipo_comision_afp
    CHECK (tipo_comision_afp IS NULL OR tipo_comision_afp IN ('FLUJO', 'MIXTA', 'SALDO'));
ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajador_modalidad
    CHECK (modalidad IS NULL OR modalidad IN ('PRESENCIAL', 'REMOTO', 'HIBRIDO'));
ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajador_tipo_cuenta
    CHECK (tipo_cuenta IS NULL OR tipo_cuenta IN ('AHORROS', 'CORRIENTE', 'CCI', 'BILLETERA'));
