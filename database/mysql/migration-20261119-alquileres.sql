-- Tabla de alquileres (caso de uso Alquilar) para una BD ya creada.
-- (Si bealquileres arranca con ddl-auto=update, Hibernate también la crearía.)
USE tysweb2627alquileres;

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
