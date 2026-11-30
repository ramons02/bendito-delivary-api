CREATE TABLE item_cardapio (
    id                BIGSERIAL PRIMARY KEY,
    nome              VARCHAR(60)    NOT NULL,
    preco             NUMERIC(10, 2) NOT NULL CHECK (preco > 0),
    data_hora_criacao TIMESTAMP      NOT NULL DEFAULT now(),
    ativo             BOOLEAN        NOT NULL DEFAULT true
);

-- O nome do item é único sem diferenciar maiúsculas de minúsculas, como no protótipo.
CREATE UNIQUE INDEX unique_item_cardapio_nome ON item_cardapio (lower(nome));
