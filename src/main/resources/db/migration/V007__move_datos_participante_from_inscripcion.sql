ALTER TABLE inscripcion DROP COLUMN nombre;

ALTER TABLE inscripcion DROP COLUMN documento;

ALTER TABLE inscripcion ALTER COLUMN participante_id SET NOT NULL;
