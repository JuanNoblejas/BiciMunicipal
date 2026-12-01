-- Cambios en la BD de usuarios para el ciudadano (enunciado 6.2.1).
-- - El ciudadano no tiene municipio ni coordenadas (RN-CIU-01): latitud y
--   longitud pasan a admitir NULL.
-- - Pago único de 100 euros del alta del ciudadano (RN-CIU-02, RN-ALQ-02):
--   id_pago guarda el identificador del pago en Stripe y hora_pago el momento
--   en que se confirmó. Si hora_pago es NULL, el ciudadano no ha pagado.
USE tysweb2627usuarios;

ALTER TABLE users
    MODIFY latitud DOUBLE NULL,
    MODIFY longitud DOUBLE NULL,
    ADD COLUMN id_pago VARCHAR(255) NULL,
    ADD COLUMN hora_pago DATETIME(6) NULL;
