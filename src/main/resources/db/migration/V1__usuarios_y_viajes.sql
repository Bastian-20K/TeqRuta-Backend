CREATE TABLE usuarios (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    password_hash VARCHAR(60) NOT NULL,
    rol VARCHAR(16) NOT NULL,
    habilitado BOOLEAN NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_usuarios_username (username),
    CONSTRAINT ck_usuarios_rol CHECK (rol IN ('TECNICO', 'SUPERVISOR', 'FINANZAS', 'ADMIN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE viajes (
    id VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    usuario_id BIGINT NOT NULL,
    tecnico VARCHAR(255) NOT NULL,
    matricula VARCHAR(255) NOT NULL,
    vehiculo VARCHAR(16) NOT NULL,
    origen VARCHAR(255) NOT NULL,
    destino VARCHAR(255) NOT NULL,
    odometro_inicio INT NOT NULL,
    inicio_utc BIGINT NOT NULL,
    modificado_utc BIGINT NOT NULL,
    odometro_fin INT,
    distancia INT,
    peajes INT,
    costo_provisional INT,
    fin_utc BIGINT,
    estado VARCHAR(16) NOT NULL,
    revision_local BIGINT NOT NULL,
    version_servidor BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY ix_viajes_usuario_inicio (usuario_id, inicio_utc, id),
    CONSTRAINT fk_viajes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT ck_viajes_estado CHECK (estado IN ('EN_CURSO', 'FINALIZADO')),
    CONSTRAINT ck_viajes_vehiculo CHECK (vehiculo IN ('Empresa', 'Particular'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
