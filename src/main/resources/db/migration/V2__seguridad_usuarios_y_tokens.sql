-- Migración del slice de seguridad: usuarios con roles y revocación persistente de tokens JWT (JTI)

CREATE SEQUENCE usuarios_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE usuarios (
    id BIGINT NOT NULL,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(120) NOT NULL,
    password VARCHAR(255) NOT NULL,
    rol VARCHAR(30) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_usuarios PRIMARY KEY (id),
    CONSTRAINT uk_usuarios_username UNIQUE (username),
    CONSTRAINT uk_usuarios_email UNIQUE (email),
    CONSTRAINT chk_usuarios_rol CHECK (rol IN ('PARTICIPANTE', 'ORGANIZADOR'))
);

CREATE TABLE revoked_tokens (
    jti VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_revoked_tokens PRIMARY KEY (jti)
);

CREATE INDEX idx_revoked_tokens_expires_at ON revoked_tokens (expires_at);
