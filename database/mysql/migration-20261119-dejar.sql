-- Caso de uso Dejar: hora a la que la bicicleta llegó a su estación, para saber
-- cuánto ha cargado la batería desde entonces (RN-BIC-03).
-- (Si bealquileres arranca con ddl-auto=update, Hibernate también la crearía.)
USE tysweb2627alquileres;

ALTER TABLE vehiculo ADD COLUMN hora_llegada DATETIME(6) NULL;
