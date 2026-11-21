-- ===== Descanso médico: documento sustentatorio (certificado médico o CITT de EsSalud) =====
-- En su propia tabla: el listado de ausencias no carga los archivos
CREATE TABLE documentos_ausencia (
    ausencia_id  BIGINT       PRIMARY KEY,
    nombre       VARCHAR(150) NOT NULL,
    tipo         VARCHAR(50)  NOT NULL,
    contenido    BYTEA        NOT NULL,
    subido_en    TIMESTAMP    NOT NULL,
    CONSTRAINT fk_documentos_ausencia FOREIGN KEY (ausencia_id) REFERENCES ausencias (id) ON DELETE CASCADE
);

-- ===== Vacaciones (D. Leg. 713): récord vacacional según la jornada semanal =====
-- 6 días por semana: 260 días efectivos al año; 5 días: 210
ALTER TABLE trabajadores ADD COLUMN dias_por_semana INTEGER DEFAULT 5 NOT NULL;
ALTER TABLE trabajadores ADD CONSTRAINT ck_trabajadores_dias_semana CHECK (dias_por_semana IN (5, 6));

-- ===== Verificación facial al marcar asistencia =====
-- Foto de referencia que el trabajador registra con su consentimiento (dato biométrico, Ley 29733) y RRHH aprueba.
-- descriptor: vector de 128 números que calcula el reconocimiento facial (face-api.js), en JSON.
CREATE TABLE rostros_trabajador (
    trabajador_id     BIGINT        PRIMARY KEY,
    foto              BYTEA         NOT NULL,
    descriptor        VARCHAR(4000) NOT NULL,
    estado            VARCHAR(10)   NOT NULL,
    consentimiento_en TIMESTAMP     NOT NULL,
    registrado_en     TIMESTAMP     NOT NULL,
    revisado_por      VARCHAR(50),
    revisado_en       TIMESTAMP,
    motivo_rechazo    VARCHAR(200),
    CONSTRAINT fk_rostros_trabajador FOREIGN KEY (trabajador_id) REFERENCES trabajadores (id),
    CONSTRAINT ck_rostros_estado CHECK (estado IN ('PENDIENTE', 'APROBADO', 'RECHAZADO'))
);

-- Cada marcación del portal queda VERIFICADA (el rostro coincide) o PENDIENTE hasta que RRHH la revise.
-- Las pendientes y rechazadas no cuentan para la asistencia ni la planilla. Las anteriores quedan verificadas.
ALTER TABLE marcaciones ADD COLUMN verificacion VARCHAR(10) DEFAULT 'VERIFICADA' NOT NULL;
ALTER TABLE marcaciones ADD COLUMN distancia_facial NUMERIC(6, 4);
ALTER TABLE marcaciones ADD COLUMN verificacion_motivo VARCHAR(150);
ALTER TABLE marcaciones ADD COLUMN revisada_por VARCHAR(50);
ALTER TABLE marcaciones ADD COLUMN revisada_en TIMESTAMP;
ALTER TABLE marcaciones ADD CONSTRAINT ck_marcaciones_verificacion CHECK (verificacion IN ('VERIFICADA', 'PENDIENTE', 'RECHAZADA'));
