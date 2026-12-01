-- Pagos de compras de bicicletas (caso de uso Comprar bicicletas, anexo 11.3).
-- beusu guarda qué pago de Stripe corresponde a cada compra de bealquileres.
USE tysweb2627usuarios;

CREATE TABLE IF NOT EXISTS pago (
    id VARCHAR(255) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    id_compra VARCHAR(255) NOT NULL,
    importe BIGINT NOT NULL,
    hora_creacion DATETIME(6) NULL,
    hora_confirmacion DATETIME(6) NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB;
