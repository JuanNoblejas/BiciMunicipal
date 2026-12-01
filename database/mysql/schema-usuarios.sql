-- Base de datos de beusu (BD Usuarios).
-- RT-ARQ-02: beusu y bealquileres utilizan bases de datos diferenciadas.
-- Ejecutar UNA vez como root (por ejemplo, desde MySQL Workbench).

CREATE DATABASE IF NOT EXISTS tysweb2627usuarios
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

-- El mismo usuario de la otra base de datos también puede usar esta.
GRANT ALL PRIVILEGES ON tysweb2627usuarios.* TO 'tysweb'@'localhost';

USE tysweb2627usuarios;

CREATE TABLE IF NOT EXISTS users (
    id VARCHAR(255) NOT NULL,
    nombre VARCHAR(255),
    apellidos VARCHAR(255),
    email VARCHAR(255) NOT NULL,
    -- municipio, latitud y longitud son NULL para los ciudadanos (RN-CIU-01).
    municipio VARCHAR(255),
    latitud DOUBLE NULL,
    longitud DOUBLE NULL,
    password VARCHAR(255),
    token_creacion VARCHAR(255),
    hora_creacion DATETIME(6) NULL,
    hora_confirmacion DATETIME(6) NULL,
    token_recuperacion VARCHAR(255),
    hora_token_recuperacion DATETIME(6) NULL,
    secret_key VARCHAR(255),
    fa2_activated BIT(1) NOT NULL DEFAULT b'0',
    session_token VARCHAR(36) NULL,
    hora_session_token DATETIME(6) NULL,
    -- Pago único del alta del ciudadano (RN-CIU-02): id del pago en Stripe
    -- y momento en que se confirmó.
    id_pago VARCHAR(255) NULL,
    hora_pago DATETIME(6) NULL,
    -- Firma del ciudadano hecha en un canvas al registrarse (imagen PNG).
    firma LONGBLOB NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_session_token UNIQUE (session_token)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS token (
    id VARCHAR(255) NOT NULL,
    -- Instante de creación usado para comprobar la caducidad del token.
    time BIGINT NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_token_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE = InnoDB;

-- Pagos de compras de bicicletas (anexo 11.3): qué pago de Stripe
-- corresponde a cada compra de bealquileres.
CREATE TABLE IF NOT EXISTS pago (
    id VARCHAR(255) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    id_compra VARCHAR(255) NOT NULL,
    importe BIGINT NOT NULL,
    hora_creacion DATETIME(6) NULL,
    hora_confirmacion DATETIME(6) NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB;

-- Copia de los usuarios que ya existían en la base de datos antigua
-- (solo si esa base de datos tiene todavía las tablas users y token).
INSERT IGNORE INTO tysweb2627usuarios.users
    (id, nombre, apellidos, email, municipio, latitud, longitud, password,
     token_creacion, hora_creacion, hora_confirmacion, token_recuperacion,
     hora_token_recuperacion, secret_key, fa2_activated, session_token,
     hora_session_token)
    SELECT id, nombre, apellidos, email, municipio, latitud, longitud, password,
     token_creacion, hora_creacion, hora_confirmacion, token_recuperacion,
     hora_token_recuperacion, secret_key, fa2_activated, session_token,
     hora_session_token
    FROM tysweb2627alquileres.users;
INSERT IGNORE INTO tysweb2627usuarios.token (id, time, user_id)
    SELECT id, time, user_id FROM tysweb2627alquileres.token;
