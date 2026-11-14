-- O identificador da transação só existe depois do pagamento pelo gateway (opcional no dicionário de dados).
ALTER TABLE cobranca ALTER COLUMN id_transacao DROP NOT NULL;
