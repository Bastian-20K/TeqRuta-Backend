CREATE TABLE boletas (
    viaje_id VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    imagen MEDIUMBLOB NOT NULL,
    tipo_mime VARCHAR(10) NOT NULL,
    tamano INT NOT NULL,
    revision_local BIGINT NOT NULL,
    modificado_utc BIGINT NOT NULL,
    PRIMARY KEY (viaje_id),
    CONSTRAINT fk_boletas_viaje FOREIGN KEY (viaje_id) REFERENCES viajes (id),
    CONSTRAINT ck_boletas_mime CHECK (tipo_mime IN ('image/jpeg', 'image/png')),
    CONSTRAINT ck_boletas_tamano CHECK (tamano BETWEEN 1 AND 2097152 AND tamano = OCTET_LENGTH(imagen)),
    CONSTRAINT ck_boletas_revision CHECK (revision_local >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
