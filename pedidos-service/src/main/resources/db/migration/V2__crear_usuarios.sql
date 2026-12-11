CREATE TABLE usuarios (
    id            UUID PRIMARY KEY,
    -- UNIQUE also builds the index that login uses to find a user by email
    email         VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    rol           VARCHAR(20)  NOT NULL,
    creado_en     TIMESTAMPTZ  NOT NULL
);
