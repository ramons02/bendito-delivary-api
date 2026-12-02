-- Campos próprios da saída no lançamento. A venda deixa os dois nulos. Nenhuma
-- saída existe antes desta entrega, então não há dados a completar.
ALTER TABLE lancamento
    ADD COLUMN categoria      VARCHAR(30),
    ADD COLUMN origem_recurso VARCHAR(20);

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_categoria
        CHECK (categoria IS NULL OR categoria IN
            ('PAGAMENTO_MOTOBOY', 'COMPRA_INSUMOS', 'COMPRA_EMERGENCIAL', 'OUTRAS_DESPESAS', 'SANGRIA'));

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_origem_recurso
        CHECK (origem_recurso IS NULL OR origem_recurso IN ('GAVETA', 'CONTA_PIX'));

-- Saída com categoria e origem do recurso e sem os campos da venda. Venda sem os
-- campos da saída.
ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_saida_campos
        CHECK (
            (tipo = 'SAIDA'
                AND categoria IS NOT NULL
                AND origem_recurso IS NOT NULL
                AND canal IS NULL
                AND forma_pagamento IS NULL)
            OR
            (tipo = 'VENDA'
                AND categoria IS NULL
                AND origem_recurso IS NULL)
        );

-- A sangria sempre sai do dinheiro da gaveta.
ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_sangria_gaveta
        CHECK (categoria IS DISTINCT FROM 'SANGRIA' OR origem_recurso = 'GAVETA');
