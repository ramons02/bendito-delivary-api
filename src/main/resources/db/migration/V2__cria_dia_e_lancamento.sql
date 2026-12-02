CREATE TABLE dia (
    id                BIGSERIAL PRIMARY KEY,
    data_inicio       DATE        NOT NULL,
    hora_inicio       TIME        NOT NULL,
    estado            VARCHAR(20) NOT NULL CHECK (estado IN ('EM_ANDAMENTO', 'ENCERRADO')),
    data_hora_criacao TIMESTAMP   NOT NULL DEFAULT now(),
    ativo             BOOLEAN     NOT NULL DEFAULT true
);

-- Só pode existir um dia em andamento. O índice parcial protege contra acessos
-- simultâneos que tentem criar dois dias ao mesmo tempo.
CREATE UNIQUE INDEX unique_dia_em_andamento ON dia (estado) WHERE estado = 'EM_ANDAMENTO';

CREATE TABLE lancamento (
    id                BIGSERIAL PRIMARY KEY,
    dia_id            BIGINT         NOT NULL REFERENCES dia (id),
    tipo              VARCHAR(10)    NOT NULL CHECK (tipo IN ('VENDA', 'SAIDA')),
    valor             NUMERIC(10, 2) NOT NULL,
    registrado_em     TIMESTAMP      NOT NULL DEFAULT now(),
    data_hora_criacao TIMESTAMP      NOT NULL DEFAULT now(),
    ativo             BOOLEAN        NOT NULL DEFAULT true
);

CREATE INDEX idx_lancamento_dia ON lancamento (dia_id);
