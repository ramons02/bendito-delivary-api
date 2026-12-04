-- Pedido do dia e os itens dele. O pedido aponta para a venda que ele lançou e não
-- copia valor, canal, forma de pagamento, valor recebido nem troco, que ficam só na
-- venda. Não há exclusão de pedido: cancelar é estornar a venda ligada.
CREATE TABLE pedido (
    id                BIGSERIAL    PRIMARY KEY,
    dia_id            BIGINT       NOT NULL REFERENCES dia (id),
    numero            INTEGER      NOT NULL,
    lancamento_id     BIGINT       NOT NULL REFERENCES lancamento (id),
    cliente           VARCHAR(60)  NOT NULL,
    telefone          VARCHAR(11),
    observacao        VARCHAR(100),
    registrado_em     TIMESTAMPTZ  NOT NULL,
    data_hora_criacao TIMESTAMP    NOT NULL DEFAULT now(),
    ativo             BOOLEAN      NOT NULL DEFAULT true,
    CONSTRAINT pedido_numero_positivo CHECK (numero > 0),
    CONSTRAINT pedido_numero_unico_no_dia UNIQUE (dia_id, numero),
    CONSTRAINT pedido_lancamento_unico UNIQUE (lancamento_id),
    CONSTRAINT pedido_cliente_aparado CHECK (btrim(cliente) = cliente AND cliente <> ''),
    CONSTRAINT pedido_telefone_formato CHECK (telefone IS NULL OR telefone ~ '^[0-9]{10,11}$'),
    CONSTRAINT pedido_observacao_aparada
        CHECK (observacao IS NULL OR (btrim(observacao) = observacao AND observacao <> ''))
);

-- Leituras dos pedidos de um dia, na ordem do registro.
CREATE INDEX idx_pedido_dia_registrado_em ON pedido (dia_id, registrado_em);

-- Nome e preço do item no momento do registro. O subtotal é calculado na leitura.
CREATE TABLE item_pedido (
    id               BIGSERIAL      PRIMARY KEY,
    pedido_id        BIGINT         NOT NULL REFERENCES pedido (id),
    posicao          INTEGER        NOT NULL,
    item_cardapio_id BIGINT         NOT NULL REFERENCES item_cardapio (id),
    nome             VARCHAR(60)    NOT NULL,
    preco_unitario   NUMERIC(10, 2) NOT NULL,
    quantidade       INTEGER        NOT NULL,
    CONSTRAINT item_pedido_posicao_positiva CHECK (posicao >= 1),
    CONSTRAINT item_pedido_posicao_unica UNIQUE (pedido_id, posicao),
    CONSTRAINT item_pedido_item_unico UNIQUE (pedido_id, item_cardapio_id),
    CONSTRAINT item_pedido_preco_positivo CHECK (preco_unitario > 0),
    CONSTRAINT item_pedido_quantidade_faixa CHECK (quantidade BETWEEN 1 AND 999)
);

-- A origem do lançamento aceita exatamente MANUAL e PEDIDO. Remove qualquer restrição
-- de valores que exista só sobre a coluna origem, qualquer que seja o nome dela, e cria
-- a restrição com nome fixo. Nenhum dado muda: até aqui toda venda é MANUAL.
DO $$
DECLARE
    restricao RECORD;
BEGIN
    FOR restricao IN
        SELECT c.conname
          FROM pg_constraint c
          JOIN pg_attribute a
            ON a.attrelid = c.conrelid
           AND a.attname = 'origem'
         WHERE c.conrelid = 'lancamento'::regclass
           AND c.contype = 'c'
           AND c.conkey = ARRAY[a.attnum]
    LOOP
        EXECUTE format('ALTER TABLE lancamento DROP CONSTRAINT %I', restricao.conname);
    END LOOP;
END
$$;

ALTER TABLE lancamento
    ADD CONSTRAINT lancamento_origem_valida CHECK (origem IN ('MANUAL', 'PEDIDO'));
