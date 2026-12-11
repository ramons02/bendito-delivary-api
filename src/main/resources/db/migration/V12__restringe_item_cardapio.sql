-- Teto do preço do item e nome sem espaços nas pontas, garantidos também pelo banco,
-- mesmo que um caminho futuro esqueça a validação. O índice único sobre lower(nome) e o
-- CHECK (preco > 0) da V1 continuam valendo.
ALTER TABLE item_cardapio
    ADD CONSTRAINT item_cardapio_preco_teto CHECK (preco <= 99999.99),
    ADD CONSTRAINT item_cardapio_nome_aparado CHECK (nome = btrim(nome) AND nome <> '');
