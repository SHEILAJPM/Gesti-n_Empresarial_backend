-- Endurece las invariantes del motor sin modificar las migraciones ya aplicadas.
ALTER TABLE asiento ADD CONSTRAINT uk_asiento_origen UNIQUE (origen_tipo, origen_id);
ALTER TABLE asiento ADD CONSTRAINT uk_asiento_reverso UNIQUE (reverso_de_id);
ALTER TABLE asiento_linea ADD CONSTRAINT uk_asiento_linea_orden UNIQUE (asiento_id, orden);
ALTER TABLE asiento_linea ADD CONSTRAINT ck_asiento_linea_un_solo_lado
    CHECK (NOT (debe > 0 AND haber > 0));
