-- ==========================================
-- MÓDULO DE IDENTIDADE E ACESSO
-- ==========================================
CREATE TYPE status_usuario AS ENUM ('ATIVO', 'INATIVO');
CREATE TYPE papel AS ENUM ('MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR');

CREATE TABLE usuario (
    id_usuario UUID PRIMARY KEY,
    nome_completo VARCHAR(120) NOT NULL,
    email VARCHAR(255) NOT NULL,
    cpf CHAR(11) NOT NULL CHECK (LENGTH(cpf) = 11),
    data_nascimento DATE NOT NULL,
    senha VARCHAR(255) NOT NULL, 
    status status_usuario NOT NULL
);

-- E-mail e CPF só precisam ser únicos entre usuários ativos.
CREATE UNIQUE INDEX idx_usuario_email_ativo
    ON usuario (email)
    WHERE status = 'ATIVO';

CREATE UNIQUE INDEX idx_usuario_cpf_ativo
    ON usuario (cpf)
    WHERE status = 'ATIVO';

CREATE TABLE papel_usuario (
    id_papel UUID PRIMARY KEY,
    id_usuario UUID NOT NULL,
    papel papel NOT NULL,
    
    CONSTRAINT fk_papel_usuario FOREIGN KEY (id_usuario) 
        REFERENCES usuario(id_usuario) ON DELETE CASCADE,
        
    CONSTRAINT uk_usuario_papel UNIQUE (id_usuario, papel)
);

CREATE TABLE sessao (
    id_sessao UUID PRIMARY KEY,
    id_usuario UUID NOT NULL,
    -- Papel com o qual o usuário se autenticou nesta sessão.
    papel papel NOT NULL,
    token VARCHAR(512) NOT NULL,
    data_criacao TIMESTAMPTZ NOT NULL,
    data_expiracao TIMESTAMPTZ NOT NULL,
    data_revogacao TIMESTAMPTZ,
    
    CONSTRAINT fk_sessao_usuario FOREIGN KEY (id_usuario) 
        REFERENCES usuario(id_usuario) ON DELETE CASCADE,
        
    CONSTRAINT uk_sessao_token UNIQUE (token)
);

-- ==========================================
-- MÓDULO DE ESPAÇOS
-- ==========================================
-- Criação dos tipos ENUM para Espaços
CREATE TYPE status_atividade AS ENUM ('ATIVO', 'INATIVO');
CREATE TYPE status_inadimplencia AS ENUM ('ADIMPLENTE', 'INADIMPLENTE');
CREATE TYPE status_reserva AS ENUM ('ATIVA', 'CANCELADA');

CREATE TABLE unidade_habitacional (
    id_unidade UUID PRIMARY KEY,
    nome VARCHAR(10) NOT NULL, 
    bloco VARCHAR(20) NOT NULL, 
    status_atividade status_atividade NOT NULL,
    status_inadimplencia status_inadimplencia NOT NULL,
    
    CONSTRAINT uk_unidade_bloco UNIQUE (nome, bloco)
);

CREATE TABLE espaco_de_lazer (
    id_espaco UUID PRIMARY KEY,
    nome VARCHAR(50) NOT NULL UNIQUE, 
    capacidade_maxima INT NOT NULL CHECK (capacidade_maxima > 0), 
    status status_atividade NOT NULL
);

CREATE TABLE turno (
    id_turno UUID PRIMARY KEY,
    id_espaco UUID NOT NULL,
    horario_inicio TIME NOT NULL,
    horario_termino TIME NOT NULL,
    
    CONSTRAINT fk_turno_espaco FOREIGN KEY (id_espaco) 
        REFERENCES espaco_de_lazer(id_espaco) ON DELETE CASCADE
);

CREATE TABLE reserva (
    id_reserva UUID PRIMARY KEY,
    id_espaco UUID NOT NULL,
    id_turno UUID NOT NULL,
    id_unidade UUID NOT NULL,
    data_reserva DATE NOT NULL,
    status status_reserva NOT NULL,
    
    CONSTRAINT fk_reserva_espaco FOREIGN KEY (id_espaco) 
        REFERENCES espaco_de_lazer(id_espaco),
    CONSTRAINT fk_reserva_turno FOREIGN KEY (id_turno) 
        REFERENCES turno(id_turno),
    CONSTRAINT fk_reserva_unidade FOREIGN KEY (id_unidade) 
        REFERENCES unidade_habitacional(id_unidade)
);

CREATE TABLE vinculo_habitacional (
    id_vinculo UUID PRIMARY KEY,
    id_usuario UUID NOT NULL,
    id_unidade UUID NOT NULL,
    
    CONSTRAINT fk_vinculo_usuario FOREIGN KEY (id_usuario) 
        REFERENCES usuario(id_usuario) ON DELETE CASCADE,
        
    CONSTRAINT fk_vinculo_unidade FOREIGN KEY (id_unidade) 
        REFERENCES unidade_habitacional(id_unidade) ON DELETE CASCADE,
        
    CONSTRAINT uk_usuario_unidade UNIQUE (id_usuario, id_unidade)
);

CREATE UNIQUE INDEX idx_unica_reserva_ativa 
ON reserva (id_espaco, id_turno, data_reserva) 
WHERE status = 'ATIVA';

-- ==========================================
-- MÓDULO DE PORTARIA E SEGURANÇA
-- ==========================================
CREATE TYPE status_visitante AS ENUM ('ATIVO', 'INATIVO');
CREATE TYPE status_encomenda AS ENUM ('PENDENTE', 'ENTREGUE', 'CANCELADA');
CREATE TYPE porte_encomenda AS ENUM ('PEQUENO', 'MEDIO', 'GRANDE');

CREATE TABLE visitante (
  id_visitante UUID PRIMARY KEY,
  nome VARCHAR(120) NOT NULL,
  cpf CHAR(11) NOT NULL CHECK (LENGTH(cpf) = 11),
  status status_visitante NOT NULL
);

-- O CPF só precisa ser único entre visitantes ativos.
CREATE UNIQUE INDEX idx_visitante_cpf_ativo
    ON visitante (cpf)
    WHERE status = 'ATIVO';

CREATE TABLE visita (
  id_visita UUID PRIMARY KEY,
  id_visitante UUID NOT NULL,
  id_unidade UUID NOT NULL,
  data_visita TIMESTAMPTZ NOT NULL,
  
  CONSTRAINT fk_visita_visitante FOREIGN KEY (id_visitante) 
      REFERENCES visitante(id_visitante),
  CONSTRAINT fk_visita_unidade FOREIGN KEY (id_unidade) 
      REFERENCES unidade_habitacional(id_unidade),
      
  CONSTRAINT uk_visita_duplicada UNIQUE (id_visitante, id_unidade, data_visita)
);

CREATE TABLE encomenda (
  id_encomenda UUID PRIMARY KEY,
  id_unidade UUID NOT NULL,
  porte porte_encomenda,
  descricao_adicional VARCHAR(255),
  data_recebimento TIMESTAMPTZ NOT NULL,
  status status_encomenda NOT NULL,
  
  CONSTRAINT fk_encomenda_unidade FOREIGN KEY (id_unidade) 
      REFERENCES unidade_habitacional(id_unidade)
);

-- ==========================================
-- MÓDULO DE FINANÇAS
-- ==========================================
CREATE TYPE status_despesa AS ENUM ('ATIVA', 'INATIVA');
CREATE TYPE status_cobranca AS ENUM ('PAGA', 'PENDENTE');

CREATE TABLE despesa (
    id_despesa UUID PRIMARY KEY,
    valor NUMERIC(10, 2) NOT NULL CHECK (valor > 0),
    detalhes VARCHAR(255) NOT NULL,
    mes_referencia DATE NOT NULL,
    status status_despesa NOT NULL
);

CREATE TABLE cobranca (
    id_cobranca UUID PRIMARY KEY,
    id_unidade UUID NOT NULL,
    -- O identificador da transação só existe depois do pagamento pelo gateway.
    id_transacao VARCHAR(255),
    valor_base NUMERIC(10, 2) NOT NULL CHECK (valor_base >= 0),
    data_vencimento DATE NOT NULL,
    mes_referencia DATE NOT NULL, 
    status status_cobranca NOT NULL,
    data_pagamento DATE,
    
    CONSTRAINT fk_cobranca_unidade FOREIGN KEY (id_unidade) 
        REFERENCES unidade_habitacional(id_unidade), 
        
    CONSTRAINT uk_cobranca_transacao UNIQUE (id_transacao),

    -- Uma unidade não pode ter duas cobranças do mesmo mês de referência.
    CONSTRAINT uk_cobranca_unidade_mes UNIQUE (id_unidade, mes_referencia)
);

-- ==========================================
-- MÓDULO DE COMUNICAÇÃO
-- ==========================================
CREATE TYPE status_comunicado AS ENUM ('ATIVO', 'INATIVO');
CREATE TYPE status_chamado AS ENUM ('ABERTO', 'EM_ANDAMENTO', 'FINALIZADO', 'CANCELADO');

CREATE TABLE comunicado (
    id_comunicado       UUID PRIMARY KEY,
    id_usuario          UUID NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    titulo              VARCHAR(100) NOT NULL,
    conteudo            TEXT NOT NULL,
    data_publicacao     TIMESTAMPTZ NOT NULL DEFAULT now(),
    status              status_comunicado NOT NULL DEFAULT 'ATIVO'
);

CREATE TABLE chamado (
    id_chamado          UUID PRIMARY KEY,
    id_unidade          UUID NOT NULL REFERENCES unidade_habitacional(id_unidade) ON DELETE RESTRICT,
    titulo              VARCHAR(100) NOT NULL,
    descricao           TEXT NOT NULL,
    data_abertura       TIMESTAMPTZ NOT NULL DEFAULT now(),
    status              status_chamado NOT NULL DEFAULT 'ABERTO'
);

CREATE TABLE historico_chamado (
    id_historico        UUID PRIMARY KEY,
    id_chamado          UUID NOT NULL REFERENCES chamado(id_chamado) ON DELETE RESTRICT,
    status_registrado   status_chamado NOT NULL,
    data_alteracao      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_comunicado_id_usuario ON comunicado (id_usuario);
CREATE INDEX idx_comunicado_ativos_data ON comunicado (data_publicacao DESC) WHERE status = 'ATIVO';

CREATE INDEX idx_chamado_id_unidade ON chamado (id_unidade);
CREATE INDEX idx_chamado_status_data ON chamado (status, data_abertura DESC);
CREATE INDEX idx_chamado_unidade_status_data ON chamado (id_unidade, status, data_abertura DESC);

CREATE INDEX idx_historico_chamado_id_chamado ON historico_chamado (id_chamado, data_alteracao);