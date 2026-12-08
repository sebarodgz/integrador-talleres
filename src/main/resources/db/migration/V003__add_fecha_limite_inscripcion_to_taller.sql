ALTER TABLE taller ADD COLUMN fecha_limite_inscripcion DATE;

UPDATE taller SET fecha_limite_inscripcion = fecha WHERE fecha_limite_inscripcion IS NULL;

ALTER TABLE taller ALTER COLUMN fecha_limite_inscripcion SET DEFAULT (CURRENT_DATE + 1);
ALTER TABLE taller ALTER COLUMN fecha_limite_inscripcion SET NOT NULL;

ALTER TABLE taller ADD CONSTRAINT ck_taller_fecha_limite
    CHECK (fecha_limite_inscripcion <= fecha);
