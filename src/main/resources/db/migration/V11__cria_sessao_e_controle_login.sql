-- HU-013: sessão do administrador guardada no servidor e controle global das tentativas de login.
-- A sessão é identificada pelo resumo SHA-256 do código do cookie; o código nunca é gravado.
-- Nenhuma linha é apagada: a sessão encerrada guarda o momento do encerramento.
CREATE TABLE sessao_admin (
    id                BIGSERIAL   PRIMARY KEY,
    token_resumo      CHAR(64)    NOT NULL,
    iniciada_em       TIMESTAMPTZ NOT NULL,
    expira_em         TIMESTAMPTZ NOT NULL,
    encerrada_em      TIMESTAMPTZ,
    data_hora_criacao TIMESTAMP   NOT NULL DEFAULT now(),
    ativo             BOOLEAN     NOT NULL DEFAULT true,
    CONSTRAINT uk_sessao_admin_token_resumo UNIQUE (token_resumo),
    CONSTRAINT ck_sessao_admin_expira_depois_do_inicio CHECK (expira_em > iniciada_em)
);

-- Linha única (id 1), travada com SELECT ... FOR UPDATE a cada tentativa de entrada.
CREATE TABLE controle_login (
    id                SMALLINT    PRIMARY KEY,
    falhas_seguidas   INTEGER     NOT NULL DEFAULT 0,
    bloqueado_ate     TIMESTAMPTZ,
    data_hora_criacao TIMESTAMP   NOT NULL DEFAULT now(),
    ativo             BOOLEAN     NOT NULL DEFAULT true,
    CONSTRAINT ck_controle_login_linha_unica CHECK (id = 1),
    CONSTRAINT ck_controle_login_falhas_nao_negativas CHECK (falhas_seguidas >= 0)
);

INSERT INTO controle_login (id, falhas_seguidas, bloqueado_ate) VALUES (1, 0, NULL);
