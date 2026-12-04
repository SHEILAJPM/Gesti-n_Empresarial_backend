-- Licencias de la ley peruana: maternidad (Ley 26644), paternidad (Ley 29409), familiar con enfermedad grave
-- (Ley 30012) y hora de lactancia (Ley 27240)
ALTER TABLE ausencias DROP CONSTRAINT ck_ausencias_tipo;
ALTER TABLE ausencias ADD CONSTRAINT ck_ausencias_tipo CHECK (tipo IN ('VACACIONES', 'DESCANSO_MEDICO', 'PERMISO_CON_GOCE',
    'PERMISO_SIN_GOCE', 'MATERNIDAD', 'PATERNIDAD', 'FAMILIAR_GRAVE', 'LACTANCIA'));
