-- USUÁRIO
ALTER TABLE usuario DROP CONSTRAINT IF EXISTS uk_usuario_email;
ALTER TABLE usuario DROP CONSTRAINT IF EXISTS uk_usuario_cpf;

CREATE UNIQUE INDEX idx_usuario_email_ativo
    ON usuario (email)
    WHERE status = 'ATIVO';

CREATE UNIQUE INDEX idx_usuario_cpf_ativo
    ON usuario (cpf)
    WHERE status = 'ATIVO';


-- VISITANTE
DO $$
DECLARE
r RECORD;
BEGIN
FOR r IN (
        SELECT constraint_name
        FROM information_schema.table_constraints
        WHERE table_name = 'visitante'
          AND constraint_type = 'UNIQUE'
    ) LOOP
        EXECUTE 'ALTER TABLE visitante DROP CONSTRAINT ' || quote_ident(r.constraint_name);
END LOOP;
END $$;

CREATE UNIQUE INDEX idx_visitante_cpf_ativo
    ON visitante (cpf)
    WHERE status = 'ATIVO';