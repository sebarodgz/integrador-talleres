INSERT INTO participante (nombre, documento)
SELECT nombre, documento
FROM inscripcion
WHERE id IN (SELECT MAX(id) FROM inscripcion GROUP BY documento);

ALTER TABLE inscripcion ADD COLUMN participante_id BIGINT;

UPDATE inscripcion i
SET participante_id = (SELECT p.id FROM participante p WHERE p.documento = i.documento);

ALTER TABLE inscripcion ADD CONSTRAINT fk_inscripcion_participante
    FOREIGN KEY (participante_id) REFERENCES participante (id);

-- Las columnas nombre y documento de inscripcion se conservan mientras la
-- aplicación siga mapeándolas. Una migración posterior las eliminará y hará
-- NOT NULL a participante_id cuando el código use la entidad Participante.
