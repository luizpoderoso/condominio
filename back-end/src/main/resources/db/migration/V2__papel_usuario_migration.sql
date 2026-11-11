CREATE TYPE papel AS ENUM ('MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR');

ALTER TABLE papel_usuario DROP CONSTRAINT papel_usuario_papel_check;

ALTER TABLE papel_usuario
    ALTER COLUMN papel TYPE papel USING papel::papel;