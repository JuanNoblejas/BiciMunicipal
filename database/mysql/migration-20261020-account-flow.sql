USE tysweb2627alquileres;

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS token_recuperacion VARCHAR(255),
    ADD COLUMN IF NOT EXISTS hora_token_recuperacion DATETIME(6) NULL;

CREATE TABLE IF NOT EXISTS token (
    id VARCHAR(255) NOT NULL,
    time BIGINT NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_token_user FOREIGN KEY (user_id) REFERENCES users (id)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE = InnoDB;
