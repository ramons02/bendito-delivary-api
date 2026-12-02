-- Valor recebido e troco da venda em dinheiro. Nas demais formas de pagamento e
-- nas saídas, os dois ficam nulos.
ALTER TABLE lancamento
    ADD COLUMN valor_recebido NUMERIC(10, 2),
    ADD COLUMN troco          NUMERIC(10, 2);

-- Vendas em dinheiro gravadas antes desta entrega: o cliente entregou o valor
-- exato, sem troco, para respeitar a restrição sem inventar troco.
UPDATE lancamento
   SET valor_recebido = valor,
       troco          = 0
 WHERE tipo = 'VENDA'
   AND forma_pagamento = 'DINHEIRO';

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_recebimento_dinheiro
        CHECK (
            (tipo = 'VENDA' AND forma_pagamento = 'DINHEIRO'
                AND valor_recebido IS NOT NULL
                AND troco IS NOT NULL
                AND valor_recebido >= valor
                AND troco = valor_recebido - valor)
            OR
            (NOT (tipo = 'VENDA' AND forma_pagamento IS NOT DISTINCT FROM 'DINHEIRO')
                AND valor_recebido IS NULL
                AND troco IS NULL)
        );

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_valor_recebido_teto
        CHECK (valor_recebido IS NULL OR valor_recebido <= 99999.99);
