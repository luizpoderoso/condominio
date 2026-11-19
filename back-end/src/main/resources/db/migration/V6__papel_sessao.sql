-- Cada sessão passa a registrar o papel com o qual o usuário se autenticou.
-- As sessões existentes são descartadas para que o NOT NULL possa ser aplicado
-- (o sistema ainda não está em produção; os usuários só precisam logar de novo).
DELETE FROM sessao;

ALTER TABLE sessao
    ADD COLUMN papel papel NOT NULL;
