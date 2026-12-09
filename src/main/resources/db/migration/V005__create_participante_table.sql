CREATE SEQUENCE participante_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE participante (
    id BIGINT DEFAULT NEXT VALUE FOR participante_seq NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    documento VARCHAR(9) NOT NULL,
    CONSTRAINT pk_participante PRIMARY KEY (id),
    CONSTRAINT uq_participante_documento UNIQUE (documento)
);
