-- Firma del ciudadano: imagen PNG que dibuja en un canvas al registrarse y que
-- se le muestra cada vez que inicia sesión.
-- beusu arranca con ddl-auto=validate, así que esta columna debe existir antes.
USE tysweb2627usuarios;

ALTER TABLE users ADD COLUMN firma LONGBLOB NULL;
