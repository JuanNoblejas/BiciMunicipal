-- Esquema MySQL para TecySWeb.
-- BD Alquileres: usada por bealquileres y simulador (RT-ARQ-02).
-- Las tablas de beusu (users y token) están en schema-usuarios.sql.

CREATE DATABASE IF NOT EXISTS tysweb2627alquileres
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE tysweb2627alquileres;

CREATE TABLE IF NOT EXISTS municipio (
    id VARCHAR(36) NOT NULL,
    name VARCHAR(255) NOT NULL,
    latitude DOUBLE,
    longitude DOUBLE,
    PRIMARY KEY (id),
    CONSTRAINT uk_municipio_name UNIQUE (name)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS feature (
    id VARCHAR(36) NOT NULL,
    idee_id VARCHAR(255),
    municipio_id VARCHAR(36),
    name VARCHAR(255),
    number VARCHAR(255),
    zip_code VARCHAR(255),
    latitude DOUBLE,
    longitude DOUBLE,
    PRIMARY KEY (id),
    KEY idx_feature_municipio_id (municipio_id),
    CONSTRAINT fk_feature_municipio
        FOREIGN KEY (municipio_id) REFERENCES municipio (id)
        ON UPDATE CASCADE
        ON DELETE CASCADE
) ENGINE = InnoDB;

-- Compras de bicicletas (caso de uso Comprar bicicletas, RN-COM-01 a RN-COM-04).
CREATE TABLE IF NOT EXISTS compra (
    id VARCHAR(36) NOT NULL,
    municipio_id VARCHAR(36) NOT NULL,
    email_empleado VARCHAR(255),
    cantidad INT NOT NULL,
    importe BIGINT NOT NULL,
    hora_prerreserva DATETIME(6),
    estado VARCHAR(20),
    PRIMARY KEY (id),
    CONSTRAINT fk_compra_municipio FOREIGN KEY (municipio_id) REFERENCES municipio (id)
) ENGINE = InnoDB;

-- Bicicleta: libre (municipio_id NULL), prerreservada (municipio_id y
-- hora_prerreserva) o asignada definitivamente (municipio_id, sin hora_prerreserva).
CREATE TABLE IF NOT EXISTS vehiculo (
    id BIGINT NOT NULL AUTO_INCREMENT,
    latitud DOUBLE,
    longitud DOUBLE,
    distancia_total DOUBLE NOT NULL DEFAULT 0.0,
    bateria DOUBLE NOT NULL DEFAULT 100.0,
    activo BIT(1) NOT NULL DEFAULT b'1',
    municipio_id VARCHAR(36),
    hora_prerreserva DATETIME(6),
    compra_id VARCHAR(36),
    -- Observación del empleado (caso de uso Gestionar bicicleta).
    observacion VARCHAR(255),
    -- Estación en la que está la bicicleta (caso de uso Ubicar bicicletas).
    estacion_id BIGINT,
    -- Cuándo llegó a esa estación (caso de uso Dejar); desde entonces carga la batería.
    hora_llegada DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_vehiculo_municipio FOREIGN KEY (municipio_id) REFERENCES municipio (id),
    CONSTRAINT fk_vehiculo_compra FOREIGN KEY (compra_id) REFERENCES compra (id)
) ENGINE = InnoDB;

-- Estaciones de recarga (caso de uso Ubicar estación, RN-EST-01 y RN-EST-02).
CREATE TABLE IF NOT EXISTS estacion (
    id BIGINT NOT NULL AUTO_INCREMENT,
    feature_id VARCHAR(36) NOT NULL,
    municipio_id VARCHAR(36) NOT NULL,
    capacidad INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_estacion_feature UNIQUE (feature_id),
    CONSTRAINT fk_estacion_feature FOREIGN KEY (feature_id) REFERENCES feature (id),
    CONSTRAINT fk_estacion_municipio FOREIGN KEY (municipio_id) REFERENCES municipio (id)
) ENGINE = InnoDB;

-- Alquileres (caso de uso Alquilar). hora_fin es NULL mientras la bicicleta no
-- se ha devuelto (caso de uso Dejar). El ciudadano se identifica por su email,
-- porque los usuarios están en la BD de beusu.
CREATE TABLE IF NOT EXISTS alquiler (
    id BIGINT NOT NULL AUTO_INCREMENT,
    email_ciudadano VARCHAR(255) NOT NULL,
    vehiculo_id BIGINT NOT NULL,
    estacion_origen_id BIGINT NOT NULL,
    estacion_destino_id BIGINT NOT NULL,
    hora_inicio DATETIME(6) NOT NULL,
    hora_fin DATETIME(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_alquiler_vehiculo FOREIGN KEY (vehiculo_id) REFERENCES vehiculo (id),
    CONSTRAINT fk_alquiler_origen FOREIGN KEY (estacion_origen_id) REFERENCES estacion (id),
    CONSTRAINT fk_alquiler_destino FOREIGN KEY (estacion_destino_id) REFERENCES estacion (id)
) ENGINE = InnoDB;

-- Sin datos de ejemplo: los municipios y sus puntos de interés se cargan desde
-- idee.es con el caso de uso Especificar municipio, y las bicicletas con
-- "Crear vehículos".
