-- Uma unidade não pode ter duas cobranças do mesmo mês de referência (vale também para emissões simultâneas).
ALTER TABLE cobranca ADD CONSTRAINT uk_cobranca_unidade_mes UNIQUE (id_unidade, mes_referencia);
