-- HU-024: as contas do administrador passam das variáveis de ambiente para o banco. As
-- variáveis só criam as contas iniciais, quando esta tabela está vazia (semeadura na subida
-- da API). Nenhuma conta é apagada: a desativação grava ativo = false.
CREATE TABLE conta_admin (
    id                BIGSERIAL   PRIMARY KEY,
    usuario           VARCHAR(60) NOT NULL,
    senha_resumo      CHAR(60)    NOT NULL,
    data_hora_criacao TIMESTAMP   NOT NULL DEFAULT now(),
    ativo             BOOLEAN     NOT NULL DEFAULT true,
    CONSTRAINT ck_conta_admin_usuario_normalizado
        CHECK (usuario = lower(btrim(usuario)) AND char_length(usuario) BETWEEN 1 AND 60)
);

CREATE UNIQUE INDEX uk_conta_admin_usuario ON conta_admin (usuario);

-- A sessão passa a ser ligada à conta e só vale com a conta ativa. Nulo só nas sessões
-- anteriores a esta migração. A coluna usuario (V14) continua como registro de quem entrou.
ALTER TABLE sessao_admin ADD COLUMN conta_id BIGINT REFERENCES conta_admin (id);

CREATE INDEX ix_sessao_admin_conta_aberta ON sessao_admin (conta_id) WHERE encerrada_em IS NULL;

-- FR-006: as contas são criadas pela semeadura, depois desta migração, então não há como
-- ligar as sessões abertas a uma conta. Elas são encerradas, e cada administrador entra de
-- novo uma vez. Nenhuma linha é apagada.
UPDATE sessao_admin SET encerrada_em = now() WHERE encerrada_em IS NULL;
